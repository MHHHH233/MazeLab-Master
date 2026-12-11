# MazeLab — Technical Manual

MazeLab is a Java 17 and JavaFX desktop lab for classical graph search. It generates editable mazes, solves them with six algorithms, and replays the cells each algorithm queued and explored. Use this manual to run a demo, explain the search rules, and trace a run through the Java code.

## Contents

1. [Run MazeLab and try a comparison](#1-run-mazelab-and-try-a-comparison)
2. [Java architecture and data model](#2-java-architecture-and-data-model)
3. [Maze generation](#3-maze-generation)
4. [The six search algorithms](#4-the-six-search-algorithms)
5. [Background work, replay, and rendering](#5-background-work-replay-and-rendering)
6. [SQLite and file formats](#6-sqlite-and-file-formats)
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
| [MainController.java](src/main/java/com/mazelab/controller/MainController.java) | Wires controls and manages the active maze, run, and comparison |
| [Maze.java](src/main/java/com/mazelab/model/Maze.java) | Stores the grid and endpoint positions, validates its shape, and provides snapshots for edits |
| [MazeGenerator.java](src/main/java/com/mazelab/generator/MazeGenerator.java) and [MazeSolver.java](src/main/java/com/mazelab/solver/MazeSolver.java) | Define the generator and solver interfaces |
| [SearchResult.java](src/main/java/com/mazelab/solver/SearchResult.java) and [SearchEvent.java](src/main/java/com/mazelab/event/SearchEvent.java) | Carry a search outcome and its ordered trace |
| [PlaybackController.java](src/main/java/com/mazelab/controller/PlaybackController.java) and [MazeCanvas.java](src/main/java/com/mazelab/view/MazeCanvas.java) | Replay the trace and draw the maze, explored cells, frontier, and solution |
| [ComparisonChartView.java](src/main/java/com/mazelab/view/ComparisonChartView.java) | Builds comparison rows and charts from the results |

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

[DatabaseManager](src/main/java/com/mazelab/db/DatabaseManager.java) initializes the SQLite tables in `data/mazelab.db` relative to the launch directory. Its test configuration can use a named in-memory database with shared caching. A keeper connection holds the database open while different DAO connections operate on it.

| Table | Stored data and access |
| --- | --- |
| `saved_mazes` | Name, dimensions, seed, generator, endpoint coordinates, ASCII layout, and creation time. [MazeDao](src/main/java/com/mazelab/db/MazeDao.java) saves, lists, reconstructs, and deletes layouts. |
| `execution_logs` | Algorithm, dimensions, seed, path-found flag, exploration and frontier counters, path length, durations, and timestamp. [ExecutionLogDao](src/main/java/com/mazelab/db/ExecutionLogDao.java) records runs, returns recent rows, and aggregates counts, successful runs, averages, and minimum path length by algorithm. |

The schema is initialized with `CREATE TABLE IF NOT EXISTS`. The historical aggregate query includes failed runs in its minimum path length, so a minimum of zero can indicate a failure. Use the per-run success flag to distinguish that case from a valid zero-move result.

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
