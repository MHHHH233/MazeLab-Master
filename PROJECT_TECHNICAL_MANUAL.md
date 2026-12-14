# MazeLab — Technical Manual

MazeLab is a Java 17 and JavaFX desktop lab for classical graph search. It generates editable mazes, solves them with six algorithms, and replays the cells each algorithm queued and explored. Use this manual to run a demo, explain the search rules, and trace a run through the Java code.

## Contents

1. [Run MazeLab and try a comparison](#1-run-mazelab-and-try-a-comparison)
2. [Java architecture and data model](#2-java-architecture-and-data-model)
   - [From startup to a button click](#from-startup-to-a-button-click)
3. [Maze generation](#3-maze-generation)
4. [The six search algorithms](#4-the-six-search-algorithms)
   - [Read the BFS Java code](#read-the-bfs-java-code)
5. [Background work, replay, and rendering](#5-background-work-replay-and-rendering)
6. [SQLite and file formats](#6-sqlite-and-file-formats)
   - [Database and DAOs](#database-and-daos)
   - [Open the database and inspect its rows](#open-the-database-and-inspect-its-rows)
   - [CRUD in the current application](#crud-in-the-current-application)
   - [Walk through the JDBC code](#walk-through-the-jdbc-code)
   - [Java presentation questions](#java-presentation-questions)
   - [Present the Java and AI flows](#present-the-java-and-ai-flows)
7. [Tests and verification](#7-tests-and-verification)
8. [Dossier du projet en français](#8-dossier-du-projet-en-français)

## 1. Run MazeLab and try a comparison

On a new PC, install Git, JDK 17, and Maven. Then follow the [README setup commands](README.md#prerequisites--toolchain-setup) to check your installation, clone the repository, and start the app.

| Command from the project folder | Purpose |
| --- | --- |
| `mvn javafx:run` | Open MazeLab |
| `mvn test` | Run the test suite |
| `mvn package` | Build the project JAR in `target` |

### First run

1. The app opens a 31 × 31 maze generated with Randomized DFS and seed 42. Leave **Breadth-First Search** selected and choose **Run search** above the maze.
2. Below the maze, use **Pause**, **Step**, **Rewind**, or the **Timeline**. Drag the timeline or focus it and use the arrow keys to seek. **Heatmap** colors explored cells by the order in which they were explored. **Speed** displays the target number of replay events per second.
3. Open **Build → Horseshoe** and choose **Compare all 6** above the maze. Read the path-length and exploration columns together. Try the same comparison on **Open Arena** or use **Braid Loops** on a generated maze to introduce alternative routes.
4. For a no-path example, use **Studio → Wall** to block every passage around the start, then run the search again. The metrics and footer both report **No path**. You can still replay the cells the solver reached.

| Where | Controls |
| --- | --- |
| Maze view | Select an algorithm, run it, compare all six, or control replay |
| Build | Set the size and seed, choose a generator, load a scenario, or braid a maze |
| Solve | Read how the selected algorithm chooses cells and whether it guarantees the shortest route |
| Studio | Draw walls, carve passages, move pins, copy ASCII, or export a PNG  |
| Storage | Save or load a database maze, open or save a `.maze` file, or export CSV |
| Comparison Dashboard | Read the six results, the explored-cells chart, and expandable single-run timing |
| Database Telemetry | Read persisted run logs |

### Read the metrics

- **Path length** counts moves. A route containing six positions took five moves. The display uses a dash when a search finds no route.
- **Vs BFS** subtracts the BFS route length from the row's route length for the same maze and pins. `0` means equal length and `+4` means four extra moves. A dash means a route or a successful BFS baseline is unavailable.
- **Explored** counts cell expansions. **Queued** counts additions to the frontier, including stack and priority-queue insertions. These are separate measures of work. Frontier additions can include repeated entries, so the count can exceed the number of distinct cells discovered.
- **Time** measures one solver invocation, including trace recording and path reconstruction where applicable. JVM warm-up, scheduling, and garbage collection can affect small measurements. Compare path length and exploration first, and repeat timings if the difference matters.

Changing the maze clears the current replay and comparison. Changing only the algorithm clears the single-run replay and keeps the comparison for the same maze.

## 2. Java architecture and data model

```text
JavaFX controls (FXML + CSS)
         |
    MainController -------> SQLite DAOs / file I/O
         |
    JavaFX Task -------> MazeGenerator or MazeSolver (pure Java)
         |                           |
         |                     SearchResult
         v                           |
   PlaybackController <------ SearchEvent list
         |
      MazeCanvas
```

| Component | Responsibility |
| --- | --- |
| [Main.java](src/main/java/com/mazelab/Main.java) | Loads FXML and CSS, creates the scene, and sets the stage size |
| [MainController.java](src/main/java/com/mazelab/controller/MainController.java) | Wires controls and coordinates the active maze, storage, runs, and comparisons |
| [MazeSolverTask.java](src/main/java/com/mazelab/service/MazeSolverTask.java) and [ComparisonBenchmarkTask.java](src/main/java/com/mazelab/service/ComparisonBenchmarkTask.java) | Run one solver or all six on a worker thread |
| [Maze.java](src/main/java/com/mazelab/model/Maze.java) | Stores the grid and endpoint positions, validates its shape, and provides snapshots for edits |
| [MazeGenerator.java](src/main/java/com/mazelab/generator/MazeGenerator.java) and [MazeSolver.java](src/main/java/com/mazelab/solver/MazeSolver.java) | Define the generator and solver interfaces |
| [SearchResult.java](src/main/java/com/mazelab/solver/SearchResult.java) and [SearchEvent.java](src/main/java/com/mazelab/event/SearchEvent.java) | Carry a search outcome and its ordered trace |
| [PlaybackController.java](src/main/java/com/mazelab/controller/PlaybackController.java) and [MazeCanvas.java](src/main/java/com/mazelab/view/MazeCanvas.java) | Replay the trace and draw the maze, explored cells, frontier, and solution |
| [ComparisonChartView.java](src/main/java/com/mazelab/view/ComparisonChartView.java) | Builds comparison rows and charts from the results |
| [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java), [ExecutionLogDao.java](src/main/java/com/mazelab/db/ExecutionLogDao.java), and [DatabaseManager.java](src/main/java/com/mazelab/db/DatabaseManager.java) | Translate Java objects into database operations, manage connections, and initialize the schema |

### From startup to a button click

1. `Main.main` calls JavaFX's `Application.launch(args)`. JavaFX starts its runtime and calls MazeLab's override of `start(Stage)`. The stage is the application window. The scene holds the tree of controls shown inside it.
2. `Main.start` finds `main-view.fxml` on the classpath. `FXMLLoader.load()` builds the controls, creates the controller named by `fx:controller`, injects fields such as `btnSaveToDb` by matching `fx:id` with `@FXML` fields, and calls `initialize()`. `Main` then creates the scene, applies the stylesheet, and shows the stage.
3. `initialize()` configures the canvas, playback, dashboard, and controls. `setupStorageTab()` registers handlers such as the one below and reads the saved-maze list. The generated default maze becomes the active `Maze` in memory.

```java
btnSaveToDb.setOnAction(e -> onSaveToDbClicked());
```

`setOnAction` is a JavaFX API. The lambda `e -> onSaveToDbClicked()` is Java syntax for the handler JavaFX calls later with an action event `e`. `onSaveToDbClicked()` is a MazeLab method. It reads the form, calls the DAO, and updates the visible status. Searches follow the same event model. Their handler selects a `MazeSolver` implementation, passes it and a maze snapshot to a task, then consumes the result in the task's completion handler. The solvers can also run directly in tests through the same interface. [Main.java](src/main/java/com/mazelab/Main.java) · [main-view.fxml](src/main/resources/com/mazelab/view/main-view.fxml) · [MainController.java](src/main/java/com/mazelab/controller/MainController.java)

### Quick definitions with examples

| Term | What it does here | Example in Darija |
| --- | --- | --- |
| **Java 17** | Runs the maze and search logic | Java kat7seb ch7al mn khatwa khassek bach twsel l-Goal. |
| **Maven** | Downloads libraries, compiles Java, and runs tests | Mlli katkteb `mvn test`, Maven kaychghgel les tests. |
| **JavaFX** | Provides the desktop window, controls, and animation | Mlli katclicki 3la **Run search**, JavaFX katwerik l-ba7t khatwa b khatwa. |
| **FXML, CSS, Canvas** | FXML lays out the controls. CSS styles them. Canvas displays the maze. | FXML kay7edded fin kayn l-bouton, CSS kay3tih l-loun, w Canvas fin kanrsmou l-maze. |
| **Heuristic** | Estimates the moves still needed to reach the goal | Ila Goal b3id 3 khatwat limen w 2 lte7t, Manhattan kat9edder 5. Ila kayn 7it, tri9 y9der ykoun twel. |

### Model, records, and interfaces

- `Maze` is an immutable class with a defensively copied `CellType[][]` grid. `withCell` and `withStartAndGoal` return new maze instances. Coordinates are zero-based. The model requires odd dimensions of at least 3 × 3, a wall perimeter, and open start and goal cells. The **Build** form accepts odd dimensions from 5 through 201.
- `Position(int row, int col)` is a Java record with value equality. It provides `translate` and `manhattanDistanceTo`. `Direction` defines the four allowed moves in the order up, down, left, right.
- `SearchEvent(long stepIndex, EventType type, Position position, List<Position> path)` represents one operation in a run. `SearchResult` carries the algorithm, success flag, route, counters, elapsed nanoseconds, and events. Both copy list inputs to protect the recorded state.
- `MazeGenerator.generate(int rows, int cols, long seed)` creates a maze. `MazeSolver.solve(Maze maze)` uses the maze endpoints, and the overload accepts explicit endpoints. An enum switch creates the corresponding implementation for the selected `AlgorithmType`.
- The grid provides constant-time cell lookup. Solvers use indexed visited, cost, and parent arrays. Parent positions reconstruct the path from the goal back to the start. A queue or stack uses `ArrayDeque`. The cost-based searches use `PriorityQueue`.

The model, generators, solvers, and event classes depend only on Java. JavaFX enters at the task and presentation layers.

## 3. Maze generation

A perfect maze is connected and acyclic. It has a single simple route between any two open cells. The carving generators work on logical cells at odd coordinates. Connecting two logical cells opens the wall between them. Using the same generator, dimensions, and seed reproduces the same generated grid.

### Randomized DFS

1. Fill the grid with walls. Open `(1, 1)` and push it onto an explicit stack.
2. At the top of the stack, select an unvisited logical neighbor two grid cells away. Open the wall between them and push the neighbor.
3. When there are no unvisited neighbors, pop to backtrack. Continue until the stack empties.

Each logical cell is visited once and has up to four candidate neighbors. Time and storage are both `O(rows × cols)`. The explicit stack holds the traversal state on the heap.

### Randomized Kruskal

Assign each logical cell to its own disjoint set. Shuffle the candidate walls with the supplied seed. Open a wall only when its two cells belong to different sets, then union those sets. Path compression and union by rank make repeated set lookups efficient. Opening only walls between different sets prevents cycles.

### Randomized Prim

Grow one connected region. Keep a list of candidate walls on the boundary and pick one with the seeded random generator. If the wall connects a visited cell to an unvisited one, open it, mark the new cell visited, and add its candidate walls. The implementation removes a selected wall by swapping with the last item and removing that last slot.

### Recursive Division

Start with an open interior. Split a chamber along its longer dimension, breaking ties with the seed. Place an even-coordinate wall with one odd-coordinate opening, then process the two resulting chambers. The implementation uses an explicit stack of chambers. A chamber with either dimension below three requires no further split.

### Braid and scenarios

**Braid Loops** shuffles odd-coordinate dead ends and attempts to open connections from a target share of them. The UI uses a factor of 35%. Each successful opening connects to an existing passage and can create a loop. **Open Arena** provides an uncluttered grid. **Horseshoe** places the start inside a U-shaped obstacle, so reaching the goal requires a detour. Loops and open areas give DFS and Greedy a chance to choose a longer route than BFS.

## 4. The six search algorithms

Each open cell is a vertex. A legal move up, down, left, or right is an edge of cost 1. A search is **complete** here if it finds a route whenever one exists on the finite grid. **Optimal** means returning the fewest moves between the chosen endpoints.

| Algorithm | Which cell is expanded next? | Shortest path on MazeLab's grid |
| --- | --- | --- |
| **BFS** | Oldest entry in a FIFO queue | Guaranteed |
| **DFS** | Newest entry in a LIFO stack | May return a longer route |
| **A\*** | Lowest `g + h` in a priority queue | Guaranteed with the supplied heuristics |
| **Dijkstra** | Lowest accumulated path cost `g` | Guaranteed |
| **Greedy Best-First** | Lowest estimated remaining distance `h` | May return a longer route |
| **Bidirectional BFS** | Next FIFO entry from the side with the smaller queue | Guaranteed on the four-neighbor, unit-cost maze grid |

### Breadth-First Search

BFS processes distance layers. It expands all vertices at distance `k` before expanding any vertex at distance `k + 1`. The first discovery of a cell fixes its minimum distance and parent. BFS is the comparison baseline because each move costs one. Its traversal cost is `O(V + E)`, with `V` open cells and `E` legal edges, in addition to allocating the grid-indexed arrays.

```text
enqueue Start and mark it visited
while the queue has entries:
    take the oldest cell
    if it is Goal, follow parents back to Start and reverse that list
    for each open, unvisited neighbor:
        mark it visited, remember its parent, and enqueue it
report No path if the queue empties
```

### Read the BFS Java code

This excerpt from [BreadthFirstSearch.java](src/main/java/com/mazelab/solver/BreadthFirstSearch.java) is the step that discovers a new neighbor inside the loop over directions.

```java
Position next = current.translate(dir.getDeltaRow(), dir.getDeltaCol());
if (maze.isInBounds(next) && maze.isOpen(next)) {
    if (!visited[next.row()][next.col()]) {
        visited[next.row()][next.col()] = true;
        parent[next.row()][next.col()] = current;
        queue.add(next);
        frontierCount++;
        events.add(SearchEvent.frontierAdded(stepIndex++, next));
    }
}
```

- **MazeLab methods and state.** `translate` computes a neighboring position. `isInBounds` and `isOpen` check whether the move is legal. `visited` is set when the cell enters the queue so two already discovered cells cannot both enqueue it. `parent` records the first route to that cell. `SearchEvent.frontierAdded` creates the event that the replay will apply later.
- **Java library and language features.** `Queue<Position>` declares the operations the algorithm needs, and `new ArrayDeque<>()` supplies the implementation. `queue.add(next)` adds at the tail and `queue.poll()` takes from the head. `row()` and `col()` are accessors Java generates for the `Position` record. `stepIndex++` passes the current step index and then advances it.
- **Result construction.** Each removal from the queue increments `exploredCount`. When the goal is removed, the solver follows `parent` from goal to start, then calls the library method `Collections.reverse(path)` to put the route in travel order. When the queue runs out, the solver returns an unsuccessful `SearchResult` with an empty path. The controller uses that same result for metrics, telemetry, and replay.

### Depth-First Search

DFS explores the most recently pushed branch first. It backtracks through the stack when a branch has no new neighbors. Its route depends on neighbor order, so the first path to the goal can be longer on a maze with loops. In a perfect maze, all successful solvers return the same unique route. They can explore very different numbers of cells along the way.

### A* and the heuristic

A* adds the best discovered cost to reach a cell, `g(n)`, to a lower-bound estimate of its remaining distance, `h(n)`. MazeLab uses Manhattan distance from the desktop UI.

```text
f(n) = g(n) + h(n)
h(n) = |row(n) − row(goal)| + |col(n) − col(goal)|
```

Manhattan distance is **admissible** because reaching the goal requires at least the total coordinate change in unit moves. It is **consistent** because one move can reduce the estimate by at most one. Thus `h(n) ≤ 1 + h(neighbor)`. Consistency keeps `f` from decreasing along a route, so a cell removed for expansion has its best cost and a closed cell does not need reopening. The goal's estimate is zero, so expanding it yields the shortest route.

The Java solver also accepts Euclidean and Chebyshev heuristics through `HeuristicType`. They give lower bounds for the four-neighbor grid. Desktop runs use the default Manhattan constructor.

### Dijkstra

Dijkstra orders the frontier by `g(n)` alone. On this unit-cost grid it finds the same minimum distance as BFS, though tie order can change the route and the explored count. The priority queue also illustrates why Dijkstra can handle varying nonnegative edge costs in a more general graph.

### Greedy Best-First Search

Greedy orders the frontier by `h(n)` alone. A candidate close to the goal appears attractive even when it lies behind a wall or was reached through a long detour. On **Horseshoe**, pause or step to see how the estimate guides the search near the obstacle. Compare **Explored** and **Vs BFS** before deciding whether the smaller search paid off.

### Bidirectional BFS

Bidirectional BFS uses two FIFO queues and two sets of visited and parent arrays. One search starts at the start pin and the other at the goal. The solver expands one cell from the side with the smaller queue, choosing the start side on a tie. On intersection, it follows both parent chains and includes the meeting cell once in the combined path.

In the four-neighbor grid, every move changes the parity of `row + col`. All routes between the same endpoints therefore share a length parity. Before the two visited sets intersect, every distance layer before the newest layer on each side is already complete. At first contact, those complete layers rule out a route two or more moves shorter, and parity rules out a route one move shorter. The returned length matches BFS on this grid.

On a tree-like graph with branching factor `b` and shortest distance `d`, two balanced waves can explore on the order of `2 × b^(d/2)` vertices instead of `b^d`. This is a branching-tree model. On a finite maze, actual work depends on obstacles and the shape of the two frontiers.

### Why this is relevant to ethical AI

MazeLab demonstrates three habits useful for evaluating automated decisions. **Transparency** comes from the trace, which shows which cells entered the frontier and when. **Reproducibility** comes from comparing on the same maze, pins, and seed or sharing a saved layout. **Accountability for trade-offs** comes from showing both the cost of the route and the work needed to find it. In a real route planner, the designer would also have to justify which costs count, such as accessibility, safety, or travel time. MazeLab's current objective is one unit per grid move.

## 5. Background work, replay, and rendering

### Run lifecycle

1. **Run search** starts a JavaFX `MazeSolverTask` with the selected solver and the immutable maze currently on screen. **Compare all 6** uses one `ComparisonBenchmarkTask`, running all six solvers sequentially on the same snapshot.
2. The tasks compute on a worker thread. The controller accepts the completion on the JavaFX application thread only when it comes from the current task. A newer maze edit, load, or generation request can invalidate the pending result. Changing algorithms invalidates a pending single-solver run. Superseded callbacks leave the current canvas, metrics, dashboard, and run log alone.
3. The accepted `SearchResult` updates the status and metrics. Its events go to the playback engine. Successfully completed computations can report either **Solved** or **No path**, and the footer retains that outcome after replay completes.
4. `System.nanoTime()` measures elapsed time within the solver. It excludes animation, chart layout, and writing the execution log. It measures elapsed duration and does not measure CPU cycles.

### Events and playback

| Event | Meaning |
| --- | --- |
| `FRONTIER_ADDED` | The solver adds a cell to its pending work |
| `CELL_EXPLORED` | The solver processes a cell |
| `PATH_FOUND` | The solver supplies the final route and replay can reveal it |
| `NO_PATH_FOUND` | A supported terminal marker for an exhausted search. The run outcome always comes from `SearchResult.pathFound()` |

An `AnimationTimer` accumulates elapsed frame time and applies a batch of events at the selected playback rate. **Play** starts or resumes the trace. **Pause** stops the timer. **Step** pauses playback and applies one event. **Rewind** clears overlays and resets the cursor while retaining the trace. At the end, **Replay** starts from the beginning. Seeking in either direction clears the overlays and reapplies the first `k` events, allowing the same visual state to be reconstructed whenever the timeline is at step `k`.

### Canvas and styles

`MazeCanvasGeometry` uses the smaller of the available width per column and height per row, normally flooring that value for pixel-aligned cells. The draw area is centered and the same geometry converts pointer positions back to cell coordinates. `MazeCanvas` layers the walls, explored cells, frontier, final path, and endpoints. The heatmap maps a cell's rank in the explored set to the violet, cyan, mint, and amber gradient. Its colors describe relative exploration order at the current replay step.

The [FXML](src/main/resources/com/mazelab/view/main-view.fxml) defines the controls and layout. The [CSS](src/main/resources/com/mazelab/css/mazelab.css) carries the Axelar palette. Orange marks the primary action and final path. Green and magenta identify the start and goal. Cyan marks frontier cells and toolbar focus.

## 6. SQLite and file formats

### Database and DAOs

**JDBC** stands for Java Database Connectivity. It is the standard Java API in `java.sql` for opening connections, sending SQL, and reading results. **SQLite** is the embedded database engine that executes the SQL and stores rows in a local file. **The Xerial SQLite JDBC driver** connects these two pieces. Maven declares it as `org.xerial:sqlite-jdbc:3.45.1.0` in [pom.xml](pom.xml).

**DAO** stands for Data Access Object. It is a design pattern. In MazeLab a DAO is a regular Java class that gives callers methods such as `saveMaze(...)` or `getRecentLogs(...)`. It owns the SQL, binds method arguments to SQL parameters, and converts returned rows into Java values. Keeping that work in the DAO lets the controller focus on the selected row, UI state, and messages.

```text
Storage or Telemetry control
        |
MainController
        |
MazeDao or ExecutionLogDao
        |
DatabaseManager.getConnection()
        |
java.sql API + Xerial SQLite driver
        |
SQLite file (data/mazelab.db)
```

| Class | Role |
| --- | --- |
| [DatabaseManager](src/main/java/com/mazelab/db/DatabaseManager.java) | Sets the JDBC URL, creates the parent directory and tables, and supplies connections. Its default singleton is shared by both DAOs. Each operation opens its own connection. |
| [MazeDao](src/main/java/com/mazelab/db/MazeDao.java) | Reads and writes `saved_mazes`. It uses [MazeSerialization](src/main/java/com/mazelab/model/MazeSerialization.java) to translate between a maze and its stored ASCII grid. |
| [ExecutionLogDao](src/main/java/com/mazelab/db/ExecutionLogDao.java) | Reads and writes `execution_logs`. It takes a `SearchResult`, a maze, and a seed when recording a run, and can group past runs by algorithm. |
| [SavedMazeRecord](src/main/java/com/mazelab/db/SavedMazeRecord.java), [ExecutionLogRecord](src/main/java/com/mazelab/db/ExecutionLogRecord.java), and [AlgorithmStats](src/main/java/com/mazelab/db/AlgorithmStats.java) | Carry a saved maze row, a run row, and a group of SQL aggregates respectively. Java generates record accessors such as `id()` and `name()`. |

`DatabaseManager` opens `jdbc:sqlite:data/mazelab.db` by calling `DriverManager.getConnection(jdbcUrl)`. The database path is relative to the application's working directory. The manager runs two `CREATE TABLE IF NOT EXISTS` statements so a first launch can create the tables and later launches can open them with the existing data. The DAOs also have constructors that accept a `DatabaseManager`. Persistence tests use those constructors to pass a fresh, named in-memory database. A keeper connection holds it open while individual DAO operations open and close their connections.

| Table | Stored data |
| --- | --- |
| `saved_mazes` | Name, dimensions, seed, generator label, start and goal coordinates, ASCII layout, and creation time. The ASCII grid preserves manual edits. |
| `execution_logs` | Algorithm label, maze dimensions and seed, path-found flag, exploration and frontier counters, path length, elapsed nanoseconds and milliseconds, and execution time. |

Each table has its own `INTEGER PRIMARY KEY AUTOINCREMENT` and a timestamp with `DEFAULT CURRENT_TIMESTAMP`. A saved maze is selected by ID, so two rows can have the same name. Execution logs have no foreign key to saved mazes and can record searches on layouts that were never saved. The full path and replay events live in `SearchResult` during the session, while the log persists summary metrics.

### Open the database and inspect its rows

`data/mazelab.db` is a binary SQLite file. Open [DB.sql](DB.sql) in your code editor to read the two `CREATE TABLE` statements. To see the saved data, open the existing `data/mazelab.db` in a SQLite database viewer and run the `SELECT` statements from the bottom of `DB.sql`. They list saved mazes, show the latest saved layout, and display the latest ten algorithm runs. In MazeLab you can also see maze records in **Storage** and run records in **Database Telemetry**.

### CRUD in the current application

| Operation | Saved mazes | Execution logs |
| --- | --- | --- |
| **Create** | `saveMaze` uses `INSERT` and returns the generated row ID. **Storage → Save** creates a new row. | `logExecution` uses `INSERT` for each accepted run result. A completed comparison normally writes six rows. |
| **Read** | `getAllSavedMazes` lists rows newest ID first. `getRecordById` reads one complete row. **Load Maze** calls `getMazeById` to rebuild the selected layout. | `getRecentLogs` reads the latest rows. The **Database Telemetry** table asks for up to 100. `getAggregatedStats` is a DAO method for historical summaries. |
| **Update** | No database update is implemented. Editing a loaded maze changes the active object, and saving it creates a new row. | There is no method to edit an existing run. |
| **Delete** | **Delete** calls `deleteMaze(id)` for the selected row. `deleteAll()` is a separate DAO method for clearing the saved-maze table. | **Clear Log History** calls `clearLogs()` for the whole log table. |

Saved mazes implement Create, Read, and Delete. Full CRUD would require an operation that updates an existing row under the same ID and a UI action that invokes it. For example, a rename would change the `name` of the selected record using a parameterized SQL `UPDATE`.

### Walk through the JDBC code

#### Create a saved maze

The controller checks for an active maze, uses the entered name or builds a default name, and passes the maze, seed, and generator label to `MazeDao.saveMaze`. The DAO calls `MazeSerialization.toAscii(maze)` to encode the grid as text. Its `INSERT` lists ten columns and ten `?` placeholders. This abbreviated excerpt shows the bindings at both ends and how the ID comes back.

```java
try (Connection conn = dbManager.getConnection();
     PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

    ps.setString(1, name.trim().isEmpty() ? "Untitled Maze" : name.trim());
    ps.setInt(2, maze.getRows());
    // The full method binds columns, seed, generator, and endpoints at positions 3–9.
    ps.setString(10, ascii);
    ps.executeUpdate();

    try (ResultSet rs = ps.getGeneratedKeys()) {
        if (rs.next()) {
            return rs.getLong(1);
        }
    }
    return -1L;
}
```

Parameters start at 1 and follow the order of the column list. `setString`, `setInt`, and `setLong` send typed values for the corresponding placeholders. The SQL and values are passed separately, so even a name containing an apostrophe is treated as data. `executeUpdate()` is JDBC's method for running writes such as `INSERT`, `UPDATE`, and `DELETE`. It returns the affected-row count. Here the DAO reads the generated ID with `getGeneratedKeys()` and `getLong(1)`, returning `-1L` if the driver supplies no key. The controller refreshes the saved-maze list and displays the returned ID. [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java)

#### List, load, or delete by ID

For the list, `getAllSavedMazes()` uses a plain JDBC `Statement` for its fixed `SELECT`. `executeQuery()` returns a `ResultSet`. The cursor starts before the first row, so `while (rs.next())` visits each row. MazeLab's `mapRecord(rs)` reads values by column name, creates the endpoint `Position` records, and returns a `SavedMazeRecord`. The controller puts these records in the JavaFX table.

Loading uses a `PreparedStatement` for `SELECT ascii_layout FROM saved_mazes WHERE id = ?`. The controller takes the selected record's `id()`, and the DAO binds it with `ps.setLong(1, id)`. If the query has a row, `MazeSerialization.fromAscii(rs.getString("ascii_layout"))` reconstructs a `Maze`. The reader gets the grid and pins from the ASCII layout. The controller calls `setMaze` to redraw the maze and clear the old replay and comparison, then restores the seed from the selected row and updates the dimension fields. A missing ID returns Java's `Optional.empty()`, which the controller handles with a status message.

Deletion uses the same ID binding with `DELETE FROM saved_mazes WHERE id = ?`. The DAO returns `ps.executeUpdate() > 0`, which indicates whether SQLite removed a row. The UI refreshes the list when the deletion succeeds. [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java) · [MainController.java](src/main/java/com/mazelab/controller/MainController.java)

#### Close resources and handle errors

`try (Connection …; PreparedStatement …)` is Java's try-with-resources syntax. It closes the statement and connection in reverse declaration order, including on early returns or exceptions. The inner resource block closes the `ResultSet` first. Both DAOs catch JDBC's checked `SQLException` and wrap it in a `RuntimeException` with operation context while keeping the original cause. The controller reports save, load, and delete errors through app status messages. Run-logging errors are written to standard error so the solver result can still be displayed.

#### Log and interpret a search

When a solver task completes and the controller accepts its result, `ExecutionLogDao.logExecution` uses a prepared `INSERT` to store the solver's algorithm, path-found flag, counters, path length, and durations together with the maze dimensions and seed. The controller writes the comparison rows one at a time, with independent inserts. Solver computation runs on a worker thread, while the normal UI storage handlers and completion callbacks call the DAOs synchronously. The recorded solver duration therefore excludes the database writes.

`getAggregatedStats()` groups the rows by algorithm and uses SQLite's `COUNT(*)`, `SUM(CASE …)`, `AVG(...)`, and `MIN(...)`. The query includes failed runs in the minimum path length, so zero can mean a failure or a valid zero-move result. Check the per-run `path_found` flag to distinguish them. The comparison dashboard uses the current in-memory results for one layout and pair of endpoints. Historical aggregates can mix runs across different layouts and conditions. [ExecutionLogDao.java](src/main/java/com/mazelab/db/ExecutionLogDao.java)

### Present the Java and AI flows

1. **For Java**, save a maze with a recognizable name, restart from the same working directory, load the row, and delete it. Trace `btnSaveToDb` to `MainController.onSaveToDbClicked()`, then `MazeDao.saveMaze(...)`, `DatabaseManager.getConnection()`, and SQLite. Point to the generated ID and explain which three CRUD operations the UI implements.
2. **For AI**, select **Horseshoe** and run **Compare all 6**. Show that all solvers receive the same maze and pins. Explain BFS's FIFO queue and how Greedy and A* choose their next cell. Use the path length and explored count to discuss the outcomes, then show the separate per-run records in **Database Telemetry**.

### Java presentation questions

**What does `Main.java` do?** It starts JavaFX with `launch(args)`. JavaFX calls `start(Stage)`, which loads the FXML with `FXMLLoader`, puts the controls in a `Scene`, applies the CSS, and shows the window. A `Stage` is the window and a `Scene` is the content inside it. [Main.java](src/main/java/com/mazelab/Main.java)

**How does a button call Java code?** The FXML declares the Save button with `fx:id="btnSaveToDb"` and names `MainController` as its controller. The loader assigns the button to the matching `@FXML` field. In `initialize()`, the controller calls `setupStorageTab()`, which registers `btnSaveToDb.setOnAction(e -> onSaveToDbClicked());`. JavaFX runs that handler when the user clicks Save. [main-view.fxml](src/main/resources/com/mazelab/view/main-view.fxml) · [MainController.java](src/main/java/com/mazelab/controller/MainController.java)

**Where does the front end meet the logic?** In `MainController`. For **Save**, the controller takes the maze and its name from the current app state, calls `MazeDao.saveMaze(...)`, then refreshes the table. For **Run search**, it hands the current maze and selected solver to `MazeSolverTask`. When the task returns a `SearchResult`, the controller updates the metrics, logs the run, and hands the events to playback. [MainController.java](src/main/java/com/mazelab/controller/MainController.java) · [MazeSolverTask.java](src/main/java/com/mazelab/service/MazeSolverTask.java)

**How does Java connect to SQLite?** The DAO calls `DatabaseManager.getConnection()`. The manager uses `DriverManager.getConnection(jdbcUrl)` with `jdbc:sqlite:data/mazelab.db`. The SQLite JDBC driver opens that local file. When an operation finishes, Java's try-with-resources closes the JDBC statement and connection. [DatabaseManager.java](src/main/java/com/mazelab/db/DatabaseManager.java) · [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java)

**When do you use `executeQuery()`, `executeUpdate()`, and `execute()`?** The DAO uses `executeQuery()` for `SELECT` and reads rows from the returned `ResultSet`. It uses `executeUpdate()` for `INSERT` and `DELETE`. That method returns the affected-row count, which `deleteMaze` checks to see whether it deleted anything. On startup the manager uses `Statement.execute()` for the two `CREATE TABLE` statements. [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java) · [DatabaseManager.java](src/main/java/com/mazelab/db/DatabaseManager.java)

**Why use `PreparedStatement`?** It lets the DAO put a `?` in SQL and pass the value separately. For example, `ps.setLong(1, id)` binds the selected maze ID to the first placeholder in `DELETE FROM saved_mazes WHERE id = ?`. [MazeDao.java](src/main/java/com/mazelab/db/MazeDao.java)

### File formats and export

A `.maze` file is UTF-8 text with equal-width rows of `#` (wall), `.` (passage), `S` (start), and `G` (goal). Save the following as a `.maze` file to try a small layout with a four-move route.

```text
#####
#S..#
###.#
#..G#
#####
```

[MazeSerialization](src/main/java/com/mazelab/model/MazeSerialization.java) encodes and decodes the grid. Preserve the ASCII file when sharing a hand-edited maze, since it captures the exact walls and pins. The file stores the layout rather than the generation settings.

[SystemFileManager](src/main/java/com/mazelab/io/SystemFileManager.java) also writes the canvas PNG via `SwingFXUtils` and `ImageIO` and exports comparison telemetry as CSV. The CSV keeps the raw fields below. To calculate the dashboard's **Vs BFS** for a successful run, subtract the successful BFS row's `Path_Length`.

```csv
Algorithm,Path_Found,Explored_Nodes,Frontier_Nodes,Path_Length,Execution_Duration_Ms
```

Durations use a decimal point in the CSV. Always read `Path_Found` before interpreting `Path_Length`, since a failed route is represented by a zero in exported data.

## 7. Tests and verification

Run `mvn test` from the project directory. The [test sources](src/test/java/com/mazelab) cover the model, generator reproducibility, search correctness, event order, replay, JavaFX wiring, persistence, file round trips, and end-to-end scenarios.

- [Tier5SolverBoundaryAndOptimalityTest](src/test/java/com/mazelab/solver/Tier5SolverBoundaryAndOptimalityTest.java) checks reachable and unreachable cases, route validity, and length parity against BFS.
- [MazeLabE2ETest](src/test/java/com/mazelab/e2e/MazeLabE2ETest.java) includes a Taguchi `L9` matrix varying dimensions, seed, solver, and start/goal placement.
- [MainControllerIntegrationTest](src/test/java/com/mazelab/controller/MainControllerIntegrationTest.java) exercises the real FXML controls, replacement of a maze during a search, correct no-path status, and timeline seeking.
- [DatabasePersistenceTest](src/test/java/com/mazelab/db/DatabasePersistenceTest.java) checks schema setup, generated IDs, row mapping, listing and deletion, execution-log reads, aggregates, and clearing the log in an isolated SQLite database.
- [MainControllerStorageIntegrationTest](src/test/java/com/mazelab/controller/MainControllerStorageIntegrationTest.java) saves and reloads through the DAO, applies the reloaded maze to the active controller, and verifies that solving writes execution history.
- [ComparisonDashboardTest](src/test/java/com/mazelab/view/ComparisonDashboardTest.java) checks the first columns, chart data, and how successful, failed, and missing baseline results are displayed.

JavaFX tests bootstrap the toolkit through `JavaFxTestSupport`. The pure engine tests can exercise the same solvers without launching the desktop app.

## 8. Dossier du projet en français

La [vidéo de démonstration sous-titrée en français](docs/demonstration-mazelab.mp4) montre le fonctionnement de l'application, les comparaisons et un cas sans chemin.

### 1. Formulation du problème

À partir d'un labyrinthe, d'une case de départ **S** et d'une case d'arrivée **G**, trouver un chemin qui respecte les murs. Pour un chemin optimal, minimiser le nombre de déplacements. Si **G** est inaccessible, afficher **No path**.

### 2. Description du problème

L'utilisateur génère ou modifie une grille, choisit un algorithme, puis lance la recherche. MazeLab affiche les cases explorées et le trajet obtenu. Cela permet de distinguer deux questions. Combien de cases l'algorithme a-t-il dû examiner ? Combien de mouvements le trajet final demande-t-il ?

### 3. Modélisation en graphe

Une case libre est un sommet `(ligne, colonne)`. Deux cases libres qui se touchent horizontalement ou verticalement sont reliées par une arête non orientée de coût 1. Il peut y avoir des cycles. L'état initial est **S**, le test de but est `case == G` et les parents mémorisés servent à reconstruire le chemin. Exemple sur cinq cases libres consécutives.

```text
S — a — b — c — G
```

Le chemin contient cinq sommets et coûte quatre déplacements. Un mur supprime la connexion entre les cases qu'il sépare.

### 4. Choix des algorithmes

| Algorithme | Raison du choix |
| --- | --- |
| **BFS** | Fournit la référence du plus court chemin. Il explore par distance croissante quand chaque déplacement coûte 1. |
| **DFS** | Montre l'effet d'une pile et de l'ordre des voisins. Il peut examiner moins de cases tout en trouvant un trajet plus long. |
| **A\*** | Évalue `g + h`. `g` est le coût déjà parcouru et `h` la distance de Manhattan. Cette estimation guide l'exploration et conserve la garantie du plus court chemin sur cette grille. |
| **Dijkstra** | Offre une référence fondée sur le coût `g` seul. Sur la grille à coût uniforme, sa longueur minimale est la même que celle de BFS. |
| **Greedy Best-First** | Isole l'effet de l'heuristique `h`. Elle oriente la recherche vers le but et peut donner un trajet plus long. |
| **BFS bidirectionnel** | Teste une recherche depuis les deux extrémités. Elle conserve la distance minimale sur cette grille et peut réduire l'exploration. |

### 5. Architecture et technologies

Le moteur en **Java 17** utilise les tableaux, les files et les piles du langage pour représenter le graphe et l'explorer indépendamment de l'interface. **JavaFX** fournit la fenêtre, le dessin du labyrinthe et les contrôles de relecture. Un calcul en arrière-plan produit un `SearchResult` et une suite de `SearchEvent` que l'interface rejoue. **Maven** gère les dépendances, la compilation et les tests. **SQLite** conserve les labyrinthes et les exécutions dans un fichier local. Les composants et les références au code figurent dans la [section architecture](#2-java-architecture-and-data-model).

Lorsqu'on clique sur **Save**, `MainController` transmet le labyrinthe à `MazeDao`. Un **DAO** (*Data Access Object*, ou objet d'accès aux données) regroupe les requêtes SQL et convertit les résultats en objets Java. `DatabaseManager` ouvre la connexion **JDBC** et le pilote SQLite exécute la requête dans `data/mazelab.db`. `MazeDao` permet de créer, lire et supprimer un labyrinthe enregistré. Modifier un labyrinthe chargé puis l'enregistrer ajoute une nouvelle ligne. La mise à jour d'une ligne existante reste à implémenter pour obtenir les quatre opérations CRUD. `ExecutionLogDao` conserve séparément les mesures issues des recherches. Le [détail du code JDBC](#walk-through-the-jdbc-code) suit l'enregistrement jusqu'à l'identifiant retourné par SQLite.

### 6. Implémentation et simulation

Lancer `mvn javafx:run` depuis le dossier du projet. Ouvrir **Build → Horseshoe**, choisir **BFS**, puis cliquer sur **Run search**. **Step** avance d'un événement et **Timeline** permet de revenir au début de l'exploration. À la fin, le trajet apparaît en orange. Pour vérifier le cas sans solution, charger **Open Arena**, puis utiliser **Studio → Wall** pour fermer les deux passages à côté du départ en haut à gauche. Relancer BFS et vérifier **No path**.

### 7. Optimisation et comparaison

Comparer les six recherches avec **Compare all 6** sur deux scénarios intégrés de 31 × 31, **Horseshoe** et **Open Arena**. Dans chaque scénario, tous les algorithmes reçoivent la même grille et les mêmes positions de départ et d'arrivée. Le nombre de cases explorées mesure l'effort de recherche, tandis que la longueur mesure la qualité du chemin. A* et le BFS bidirectionnel sont les deux méthodes évaluées pour réduire l'exploration tout en conservant la longueur optimale. Le temps de calcul dans le CSV correspond à une exécution par algorithme et dépend de la machine et de l'échauffement de la JVM.

### 8. Résultats mesurés

| Algorithme | Horseshoe, pas | Horseshoe, cases explorées | Open Arena, pas | Open Arena, cases explorées |
| --- | ---: | ---: | ---: | ---: |
| BFS | 44 | 792 | 56 | 841 |
| DFS | 284 | 465 | 448 | 449 |
| A* | 44 | 192 | 56 | 57 |
| Dijkstra | 44 | 792 | 56 | 841 |
| Greedy Best-First | 44 | 144 | 56 | 57 |
| BFS bidirectionnel | 44 | 519 | 56 | 784 |

Ces chiffres proviennent du tableau de bord. Les exports contiennent aussi les ajouts à la frontière et les durées brutes. [Export Horseshoe](docs/resultats/horseshoe.csv) · [Export Open Arena](docs/resultats/open-arena.csv)

### 9. Interprétation des résultats

- **A\*** atteint les mêmes longueurs que BFS. Il examine environ **76 %** de cases en moins dans Horseshoe et **93 %** de moins dans Open Arena.
- Sur Horseshoe, **DFS** examine 465 cases, mais son trajet compte 284 pas, soit **240 de plus** que BFS. Le compteur d'exploration et la qualité du chemin répondent à deux questions différentes.
- **Greedy** obtient ici un chemin optimal sur les deux scénarios. Sa priorité dépend seulement de la distance estimée, ce qui lui permet aussi de choisir un détour plus long sur d'autres grilles.
- Le **BFS bidirectionnel** réduit davantage l'exploration sur Horseshoe que sur Open Arena. Le gain varie avec la forme du labyrinthe et la progression des deux recherches.

### 10. Discussion et perspectives

MazeLab modélise des déplacements de coût uniforme sur une grille fixe à quatre directions. Pour étudier l'effet du relief ou du trafic, on pourrait introduire des coûts positifs différents selon les cases et comparer Dijkstra avec A* muni d'une heuristique adaptée. Pour comparer les durées, on pourrait répéter chaque exécution après échauffement, faire varier l'ordre des algorithmes et publier la médiane.
