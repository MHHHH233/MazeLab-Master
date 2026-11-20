# MazeLab — Technical & Architectural Reference Manual

> **Comprehensive Technical Specification & Engineering Manual**  
> Covering the Java 17 Engine, Discrete Graph Traversal Mathematics, Embedded SQLite JDBC Persistence, System File I/O Architecture, and Axelar Command-Center UI/UX System.

---

## Table of Contents

1. [Executive Overview & Architectural Philosophy](#1-executive-overview--architectural-philosophy)
2. [Modern Java 17 Core Architecture & Language Idioms](#2-modern-java-17-core-architecture--language-idioms)
   - [Immutable Records as Domain Building Blocks](#immutable-records-as-domain-building-blocks)
   - [Sealed Contracts & Polymorphic Interfaces](#sealed-contracts--polymorphic-interfaces)
   - [High-Performance Data Structures & Memory Layout](#high-performance-data-structures--memory-layout)
   - [Monotonic Profiling & Nanosecond Clocks](#monotonic-profiling--nanosecond-clocks)
   - [Concurrency, Task Scheduling & Headless Thread Safety](#concurrency-task-scheduling--headless-thread-safety)
3. [Maze Generation Mechanics & Graph Theory](#3-maze-generation-mechanics--graph-theory)
   - [Iterative Randomized DFS (Explicit Heap Stack)](#iterative-randomized-dfs-explicit-heap-stack)
   - [Randomized Kruskal's MST (Disjoint Set Union / Union-Find)](#randomized-kruskals-mst-disjoint-set-union--union-find)
   - [Randomized Prim's Algorithm (Frontier Expansion)](#randomized-prims-algorithm-frontier-expansion)
   - [Recursive Division (Binary Space Partitioning)](#recursive-division-binary-space-partitioning)
   - [Braid Maze Topology & Dead-End Elimination](#braid-maze-topology--dead-end-elimination)
4. [Pathfinding Algorithms: Mathematics & Mechanics](#4-pathfinding-algorithms-mathematics--mechanics)
   - [Breadth-First Search (BFS)](#breadth-first-search-bfs)
   - [Depth-First Search (DFS)](#depth-first-search-dfs)
   - [A* Search (Manhattan Admissible Heuristic)](#a-search-manhattan-admissible-heuristic)
   - [Dijkstra's Algorithm (Uniform Cost Search)](#dijkstras-algorithm-uniform-cost-search)
   - [Greedy Best-First Search & The Local Minima Trap](#greedy-best-first-search--the-local-minima-trap)
   - [Bidirectional BFS & Search Space Reduction](#bidirectional-bfs--search-space-reduction)
   - [Mathematical Optimality Parity Theorems](#mathematical-optimality-parity-theorems)
5. [Event-Driven Playback Engine & Canvas Rendering](#5-event-driven-playback-engine--canvas-rendering)
   - [Decoupled Trace-and-Replay Pattern](#decoupled-trace-and-replay-pattern)
   - [Playback State Machine](#playback-state-machine)
   - [Precision Timeline Seeker & Bidirectional Scrubbing](#precision-timeline-seeker--bidirectional-scrubbing)
   - [Radar Heatmap Visualization](#radar-heatmap-visualization)
   - [Canvas Geometry & Integer Pixel Snapping](#canvas-geometry--integer-pixel-snapping)
6. [Embedded SQLite Database Persistence (JDBC Layer)](#6-embedded-sqlite-database-persistence-jdbc-layer)
   - [DatabaseManager & Connection Lifecycle](#databasemanager--connection-lifecycle)
   - [Data Access Object (DAO) Pattern](#data-access-object-dao-pattern)
   - [Schema Definition & Automated Migrations](#schema-definition--automated-migrations)
   - [SQL Aggregation & Statistical Telemetry](#sql-aggregation--statistical-telemetry)
7. [System File I/O Engine](#7-system-file-io-engine)
   - [ASCII Serialization & Native `.maze` File Format](#ascii-serialization--native-maze-file-format)
   - [High-Resolution PNG Canvas Snapshots](#high-resolution-png-canvas-snapshots)
   - [RFC-4180 Benchmark CSV Telemetry Export](#rfc-4180-benchmark-csv-telemetry-export)
8. [Command-Center UI/UX Design System](#8-command-center-uiux-design-system)
   - [4-Tab Workflow Organization](#4-tab-workflow-organization)
   - [Persistent Execution Metrics HUD](#persistent-execution-metrics-hud)
   - [Axelar Dark Palette & CSS Tokens](#axelar-dark-palette--css-tokens)
9. [Test Suite Architecture & Verification Strategy](#9-test-suite-architecture--verification-strategy)
   - [Headless JavaFX Bootstrapping](#headless-javafx-bootstrapping)
   - [Taguchi Combinatorial Matrix & Invariant Testing](#taguchi-combinatorial-matrix--invariant-testing)

---

## 1. Executive Overview & Architectural Philosophy

**MazeLab** is designed from first principles with a strict **two-tier decoupled architecture**:

```
+=============================================================================+
|                       MAZELAB APPLICATION TOPOLOGY                          |
+=============================================================================+
|                                                                             |
|   +---------------------------------------------------------------------+   |
|   |         PRESENTATION LAYER (JavaFX 17+ / FXML / CSS Engine)         |   |
|   |                                                                     |   |
|   |   +--------------------+     +-------------------+     +---------+  |   |
|   |   |   MainController   |<--->|PlaybackController|<--->|MazeCanv.|  |   |
|   |   +---------+----------+     +-------------------+     +---------+  |   |
|   |             |                                                       |   |
|   |             | Non-blocking worker threads (javafx.concurrent.Task)  |   |
|   |             v                                                       |   |
|   |   +--------------------+     +--------------------+                 |   |
|   |   |   MazeDao (JDBC)   |     | SystemFileManager  |                 |   |
|   |   +---------+----------+     +---------+----------+                 |   |
|   +-------------|--------------------------|----------------------------+   |
|                 |                          |                                |
|                 | Pure Data Transfers      | Pure Data Transfers            |
|                 v                          v                                |
|   +---------------------------------------------------------------------+   |
|   |             DOMAIN & ENGINE LAYER (Pure Headless Java 17)           |   |
|   |                                                                     |   |
|   |   - Position / CellType / Maze (Immutable Records & Grid Primitives)|   |
|   |   - MazeGenerator: DFS, Kruskal, Prim, Recursive Division           |   |
|   |   - MazeSolver: BFS, DFS, A*, Dijkstra, Greedy, Bidirectional BFS   |   |
|   |   - SearchEvent & SearchResult (Immutable Traversal Telemetry)      |   |
|   +---------------------------------------------------------------------+   |
|                                                                             |
+=============================================================================+
```

### Key Engineering Invariants
1. **Zero UI Leaks in the Domain**: The graph models, generators, solvers, and persistence entities have **zero references** to `javafx.*` classes. They run 100% headlessly on any standard Java 17+ JVM.
2. **Deterministic Reproducibility**: Given the same grid dimensions and integer seed, maze generators generate bit-exact, identical grid configurations.
3. **Sub-Millisecond Profiling**: Algorithmic benchmarking uses monotonic high-precision system clocks (`System.nanoTime()`) rather than wall-clock time, isolating traversal logic from garbage collection and UI overhead.
4. **Offline Replay Invariance**: Solvers solve the maze in background threads in fractions of a millisecond and emit an ordered event stream (`SearchEvent`). The UI replays this trace offline at human-readable speeds (1x to 100x) without freezing the user interface.

---

## 2. Modern Java 17 Core Architecture & Language Idioms

### Immutable Records as Domain Building Blocks

Java 17 `record`s are shallowly immutable, transparent data carriers. MazeLab leverages records to guarantee thread-safe data sharing across background worker threads and the JavaFX Application Thread without requiring manual synchronization or defensive cloning:

- `Position(int row, int col)`:
  - Canonical coordinate in the discrete grid.
  - Features utility methods `up()`, `down()`, `left()`, `right()`, and `manhattanDistanceTo(Position other)`:
    $$\text{dist}(P_1, P_2) = |r_1 - r_2| + |c_1 - c_2|$$
- `SearchEvent(int stepIndex, EventType type, Position position)`:
  - Atomic state change emitted during pathfinding (frontier enqueue, cell exploration, terminal path node).
- `SearchResult(...)`:
  - Immutable encapsulation of the solved path, exploration counts, duration in nanoseconds, and the complete sequence of search events.
- `SavedMazeRecord(...)`, `ExecutionLogRecord(...)`, `AlgorithmStats(...)`:
  - Strongly typed Data Transfer Objects (DTOs) mirroring SQLite database tables.

```java
public record Position(int row, int col) {
    public int manhattanDistanceTo(Position target) {
        return Math.abs(this.row - target.row()) + Math.abs(this.col - target.col());
    }
}
```

### Sealed Contracts & Polymorphic Interfaces

Generators and solvers implement clean, decoupled interfaces:
- `MazeGenerator`: `Maze generate(int rows, int cols, long seed)`
- `MazeSolver`: `SearchResult solve(Maze maze)`

Solvers are instantiated via an exhaustive pattern-matching factory:

```java
public static MazeSolver createSolver(AlgorithmType type) {
    return switch (type) {
        case BFS -> new BreadthFirstSearch();
        case DFS -> new DepthFirstSearch();
        case ASTAR -> new AStarSearch();
        case DIJKSTRA -> new DijkstraSearch();
        case GREEDY_BEST_FIRST -> new GreedyBestFirstSearch();
        case BIDIRECTIONAL_BFS -> new BidirectionalBfs();
    };
}
```

### High-Performance Data Structures & Memory Layout

Grid algorithms spend 95% of their execution time checking cell states, neighbors, and wall boundaries. To eliminate boxing/unboxing overhead and avoid pointer-chasing in the JVM heap:
1. `Maze` internally stores walls as a contiguous two-dimensional primitive boolean array: `boolean[][] walls`.
2. Solvers track closed/visited sets using primitive arrays: `boolean[][] visited` or `int[][] costSoFar`.
   - Cell lookup is $O(1)$ directly mapped to indexed memory: `visited[row][col]`.
3. Breadth-First Search uses `ArrayDeque<Position>` rather than `LinkedList` to maximize CPU cache locality.
4. Priority Queues (A*, Dijkstra, Greedy) use indexed comparator lambdas over binary heaps for $O(\log V)$ insertions and extractions.

### Monotonic Profiling & Nanosecond Clocks

To record realistic durations down to fractions of a millisecond, MazeLab measures traversal execution using `System.nanoTime()`:

```java
long startNanos = System.nanoTime();
// ... execute traversal ...
long durationNanos = System.nanoTime() - startNanos;
double durationMillis = durationNanos / 1_000_000.0;
```

Unlike `System.currentTimeMillis()`, which queries wall-clock time and is subject to NTP clock adjustments and operating system drift, `System.nanoTime()` is strictly monotonic and measures elapsed CPU cycles.

### Concurrency, Task Scheduling & Headless Thread Safety

MazeLab employs a multi-threaded execution model based on `javafx.concurrent.Task`:
- Long-running generation, single solves, and multi-algorithm batch benchmarks run inside worker threads spawned by the controller.
- Background tasks post progress and completion results back to the JavaFX Application Thread through `task.setOnSucceeded(...)`.
- **Defensive Headless Execution**: During unit test execution, the JavaFX platform may run headlessly or without an active event dispatch loop. The controller encapsulates UI updates in `runOnFxThread(Runnable)`:

```java
private void runOnFxThread(Runnable action) {
    try {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    } catch (IllegalStateException e) {
        // Toolkit not initialized in headless unit test
        action.run();
    }
}
```

---

## 3. Maze Generation Mechanics & Graph Theory

In graph-theoretic terms, a **perfect maze** is a spanning tree over a grid graph $G = (V, E)$ where vertices represent open passages and edges represent corridor connections. A perfect maze has **no cycles** and **no unreachable areas**: between any two passage cells there exists exactly one simple path.

```
+---+---+---+---+---+
| S   *   * |       |    Start (1,1) -> Goal (3,3)
+---+---+   +---+   +    Exactly one unique path exists
|       | *   * |   |    in an unbraided spanning tree.
+   +---+---+   +   +
|           | G     |
+---+---+---+---+---+
```

### Iterative Randomized DFS (Explicit Heap Stack)

The classic Recursive Backtracker algorithm often causes `StackOverflowError` in default JVMs when generating grids exceeding $101 \times 101$, because recursive depth equals $O(R \cdot C)$. MazeLab implements an **iterative randomized DFS** with an explicit heap-allocated stack (`ArrayDeque<Position>`):

1. Initialize all cells as `WALL` (`#`).
2. Mark Start cell $(1,1)$ as `OPEN` (`.`) and push it onto the stack.
3. While the stack is not empty:
   - Peek at current cell $u$.
   - Gather all unvisited neighbors at step distance 2 (skipping perimeter walls).
   - If unvisited neighbors exist:
     - Pick one at random using a pseudo-random number generator (`Random(seed)`).
     - Carve the intervening wall cell between $u$ and $v$ (step distance 1).
     - Carve destination cell $v$.
     - Push $v$ onto the stack.
   - Else:
     - Pop $u$ from the stack (backtrack).
4. Time Complexity: $\mathcal{O}(R \cdot C)$ | Space Complexity: $\mathcal{O}(R \cdot C)$ on heap.

### Randomized Kruskal's MST (Disjoint Set Union / Union-Find)

Kruskal's algorithm views maze generation as constructing a Minimum Spanning Tree from a randomized edge weighting:
1. Every grid cell $(r, c)$ at odd coordinates starts in its own disjoint set.
2. Enumerate all interior candidate walls between adjacent odd cells.
3. Shuffle candidate walls uniformly at random using the seed.
4. For each candidate wall $(u, v)$:
   - Query `find(u)` and `find(v)` in the Disjoint Set Union (DSU) structure.
   - If `find(u) != find(v)`:
     - Carve the wall into an open passage.
     - Call `union(u, v)` with path compression and rank heuristics.
5. Produces mazes with a **high branching factor** and short dead-ends.

### Randomized Prim's Algorithm (Frontier Expansion)

Prim's algorithm grows a single connected tree outward from an initial seed:
1. Start with an arbitrary cell and mark it as visited.
2. Add its neighboring walls to a dynamic frontier list.
3. While the frontier list is not empty:
   - Pick a wall at random from the frontier list.
   - If only one of the two cells divided by the wall is visited:
     - Carve passage through the wall.
     - Mark the unvisited cell as visited and add its neighboring walls to the frontier.
   - Remove the wall from the list.
4. Produces radial mazes with balanced corridor lengths.

### Recursive Division (Binary Space Partitioning)

Unlike additive tree carvers, Recursive Division is a **subtractive wall placement** algorithm:
1. Start with a completely empty open chamber bounded by perimeter walls.
2. If width or height is less than 3, terminate.
3. Choose orientation (horizontal or vertical wall), biasing toward dividing the longer dimension.
4. Build a solid dividing wall across the chamber at an even index.
5. Punch a single random hole through the wall at an odd index to preserve connectivity.
6. Recursively divide the two resulting sub-chambers.
7. Produces geometric, architectural environments reminiscent of rooms and avenues.

### Braid Maze Topology & Dead-End Elimination

Standard spanning trees contain many dead ends (degree-1 vertices). In game AI and pathfinding research, testing cyclic graphs with alternative corridors is essential:
- `BraidSupport.braid(Maze maze, double braidRatio, long seed)`:
  - Scans the grid for dead ends (open cells with 3 wall neighbors).
  - For each dead end, with probability `braidRatio` (default 35%), removes a wall adjacent to another open passage.
  - Converts dead ends into loops, transforming the tree into a general planar graph with multiple valid paths.

---

## 4. Pathfinding Algorithms: Mathematics & Mechanics

| Algorithm | Data Structure | Optimality Guarantee | Completeness | Heuristic Bias | Exploration Volume |
|:---|:---|:---:|:---:|:---|:---|
| **Breadth-First Search (BFS)** | FIFO Queue (`ArrayDeque`) | **Guaranteed Shortest** | Complete | None ($h=0$) | Exhaustive ($360^\circ$ radial) |
| **Depth-First Search (DFS)** | LIFO Stack (`ArrayDeque`) | Non-Optimal | Complete | None | Deep probe / wandering |
| **A\* Search** | Priority Queue | **Guaranteed Shortest** | Complete | Manhattan ($f = g + h$) | Focused directed cone |
| **Dijkstra Search** | Priority Queue | **Guaranteed Shortest** | Complete | Exact cost ($f = g$) | Concentric uniform rings |
| **Greedy Best-First** | Priority Queue | Non-Optimal | Complete | Heuristic only ($f = h$) | Aggressive / Trap-vulnerable |
| **Bidirectional BFS** | Dual FIFO Queues | **Guaranteed Shortest** | Complete | None ($h=0$) | Dual intersecting waves |

---

### Breadth-First Search (BFS)
Explores outward in uniform concentric rings:
$$Frontier = \{v \in V \mid \text{dist}(Start, v) = k\}$$
Because edge weights are uniform ($w(e) = 1$), the first time the Goal node is dequeued from the FIFO queue, the path discovered is guaranteed to have minimal edge count.

### Depth-First Search (DFS)
Pushes unvisited neighbors onto a LIFO stack. It plunges deep along a single corridor until hitting a dead end, then backtracks. It generates valid, continuous solutions but often produces winding paths far longer than optimal.

### A* Search (Manhattan Admissible Heuristic)
A* evaluates candidate positions using the cost function:
$$f(n) = g(n) + h(n)$$
where:
- $g(n)$: Exact path length from $Start$ to node $n$.
- $h(n)$: Estimated distance from $n$ to $Goal$.

In a 4-directional grid without diagonal movement, the Manhattan distance is:
$$h(n) = |n_{row} - Goal_{row}| + |n_{col} - Goal_{col}|$$

#### Proof of Optimality (Admissibility & Consistency)
1. **Admissibility**: Because any passage in a 4-connected grid requires at least one vertical or horizontal step per coordinate difference, the Manhattan distance never overestimates the true remaining distance:
   $$h(n) \le h^*(n) \quad \forall n$$
2. **Consistency (Triangle Inequality)**: For any neighbor $n'$ of $n$ with step cost $c(n, n') = 1$:
   $$h(n) \le c(n, n') + h(n')$$
   Because $h(n)$ is consistent, A* using a closed set is guaranteed to find the shortest path without needing to reopen closed nodes.

### Dijkstra's Algorithm (Uniform Cost Search)
Dijkstra operates identically to A* with $h(n) = 0$, evaluating $f(n) = g(n)$. It expands candidate cells strictly by accumulated cost. On an unweighted grid, Dijkstra expands identical node volumes to BFS, proving that A*'s heuristic is an informed directional pruning of Dijkstra's uniform expansion.

### Greedy Best-First Search & The Local Minima Trap
Greedy Best-First evaluates:
$$f(n) = h(n)$$
It ignores past path cost $g(n)$ and always steps toward the cell with the lowest Manhattan distance to the Goal.
- **Strength**: In wide-open rooms or direct corridors, it dashes to the goal in near-linear time ($O(d)$).
- **Vulnerability (Concave Traps)**: When facing a concave obstacle (e.g., MazeLab's "Horseshoe Trap"), Greedy charges into the interior of the dead end, filling the trap completely before backtracking out, demonstrating the peril of pure greed without path-cost memory.

### Bidirectional BFS & Search Space Reduction
Bidirectional BFS runs two simultaneous FIFO searches:
- Forward queue expanding from $Start$.
- Backward queue expanding from $Goal$.
- Two visited maps: `visitedForward` and `visitedBackward`.

When a forward expansion encounters a node in `visitedBackward` (or vice-versa), an intersection meeting point $M$ is discovered:
$$\text{Path} = \text{Reconstruct}(Start \to M) \cup \text{Reconstruct}(M \to Goal)$$

#### Theoretical Complexity Gain
If a graph has branching factor $b$ and optimal distance $d$:
- Unidirectional BFS searches: $\mathcal{O}(b^d)$ nodes.
- Bidirectional BFS searches: $\mathcal{O}(2 \cdot b^{d/2})$ nodes.
- For $b = 3$ and $d = 20$:
  - Unidirectional: $3^{20} \approx 3.48 \times 10^9$ expansions.
  - Bidirectional: $2 \cdot 3^{10} \approx 1.18 \times 10^5$ expansions (**~29,000x reduction**).

---

## 5. Event-Driven Playback Engine & Canvas Rendering

### Decoupled Trace-and-Replay Pattern

To provide high-frame-rate, smooth animations without stalling background solvers, MazeLab decouples traversal from visualization:
1. The background thread computes the solution in microsecond bursts and produces a sequence of immutable `SearchEvent`s:
   - `FRONTIER_ADDED(step, pos)`: Node inserted into priority queue / FIFO queue.
   - `CELL_EXPLORED(step, pos)`: Node dequeued and evaluated.
   - `PATH_FOUND(step, pos)`: Terminal step reconstructing the final shortest path.
2. The UI receives the `SearchResult` and passes the event list to `PlaybackController`.
3. JavaFX `AnimationTimer` fires at 60 FPS, advancing a frame accumulator based on the speed slider ($1\times$ to $100\times$) and batching event execution.

### Playback State Machine

```
     +-----------------------------------------+
     |                                         |
     v                                         |
 [ IDLE ] --- play() ---> [ PLAYING ] --- pause() ---> [ PAUSED ]
     ^                         |                          |
     |                         | (reach end of trace)     |
     +------ reset() ----------+--------------------------+
     |                         |
     +--- [ COMPLETED ] <------+
```

- **Deferred Path Reveal**: The final solution path is strictly hidden until the `PATH_FOUND` events fire, preserving educational tension during exploration.

### Precision Timeline Seeker & Bidirectional Scrubbing

A timeline slider binds directly to `playbackController.getCurrentStep()` / `getTotalSteps()`:
- Dragging the seeker allows scrubbing backward or forward to any arbitrary step $k$.
- When scrubbing backward, the canvas resets and replays the first $k$ events instantaneously.
- When scrubbing forward, subsequent events are fast-forwarded to $k$.

### Radar Heatmap Visualization

The radar heatmap visualizes the discovery wave over time:
- For every explored cell, its discovery step $s$ is normalized against the total steps $S$:
  $$\alpha = \frac{s}{S} \in [0.0, 1.0]$$
- Interpolated across a chromatic gradient:
  $$\text{Deep Violet } (\alpha = 0.0) \longrightarrow \text{Electric Cyan } (\alpha = 0.33) \longrightarrow \text{Mint Green } (\alpha = 0.66) \longrightarrow \text{Golden Amber } (\alpha = 1.0)$$
- Highlights the geometric search front differences between BFS (circular waves), DFS (winding branches), and A* (elliptical cone).

### Canvas Geometry & Integer Pixel Snapping

Rendering a dynamic grid at 60 FPS without blurry borders requires coordinate projection math:
- `MazeCanvasGeometry` calculates the exact bounding box preserving a 1:1 aspect ratio:
  $$\text{cellSize} = \min\left(\left\lfloor\frac{W}{cols}\right\rfloor, \left\lfloor\frac{H}{rows}\right\rfloor\right)$$
- Centering offsets:
  $$X_{offset} = \left\lfloor\frac{W - cols \cdot \text{cellSize}}{2}\right\rfloor, \quad Y_{offset} = \left\lfloor\frac{H - rows \cdot \text{cellSize}}{2}\right\rfloor$$
- Every cell boundary is snapped to whole device pixels, preventing fractional antialiasing fuzziness on High-DPI displays.

---

## 6. Embedded SQLite Database Persistence (JDBC Layer)

```
+=============================================================================+
|                      SQLITE JDBC PERSISTENCE SUBSYSTEM                      |
+=============================================================================+
|                                                                             |
|   DatabaseManager (Singleton Connection Manager)                            |
|   - URL: jdbc:sqlite:data/mazelab.db (or in-memory shared cache)            |
|   - Auto-creates data/ directory on startup                                 |
|   - Executes automated table migrations                                     |
|                                                                             |
|           +-----------------------------------+                             |
|           |                                   |                             |
|           v                                   v                             |
|     +-----------+                       +------------------+                |
|     |  MazeDao  |                       | ExecutionLogDao  |                |
|     +-----+-----+                       +--------+---------+                |
|           |                                      |                          |
|           v                                      v                          |
|     [saved_mazes table]                 [execution_logs table]              |
|     - id (PK AUTOINCREMENT)             - id (PK AUTOINCREMENT)             |
|     - name, rows, cols, seed            - algorithm, maze_rows, maze_cols   |
|     - generator, start/goal pos         - path_found, explored_count        |
|     - ascii_layout, created_at          - frontier_count, path_length       |
|                                         - duration_ms, executed_at          |
+=============================================================================+
```

### DatabaseManager & Connection Lifecycle

`DatabaseManager` manages SQLite database connections via standard JDBC (`java.sql.*`):
- Default location: `data/mazelab.db`.
- **Shared In-Memory Testing Support**:
  In-memory SQLite connections (`jdbc:sqlite::memory:`) normally delete all schema and data as soon as a connection is closed. `DatabaseManager` solves this for test suites by generating a unique shared in-memory URI:
  ```java
  this.jdbcUrl = "jdbc:sqlite:file:memdb_" + System.nanoTime() + "?mode=memory&cache=shared";
  this.keepAliveConnection = DriverManager.getConnection(this.jdbcUrl);
  ```
  Holding `keepAliveConnection` open keeps the in-memory database alive across independent DAO connection calls, allowing full automated test coverage with zero disk footprint.

### Data Access Object (DAO) Pattern

1. **`MazeDao`**:
   - `long saveMaze(String name, Maze maze, long seed, String generator)`: Uses `PreparedStatement` with `RETURN_GENERATED_KEYS`.
   - `Optional<Maze> getMazeById(long id)`: Reconstitutes an active `Maze` instance from the stored ASCII layout.
   - `List<SavedMazeRecord> getAllSavedMazes()`: Queries all records sorted by `id DESC`.
   - `boolean deleteMaze(long id)`: Removes specific maze.
2. **`ExecutionLogDao`**:
   - `long logExecution(SearchResult result, Maze maze, long seed)`: Automatically invoked whenever any search completes.
   - `List<ExecutionLogRecord> getRecentLogs(int limit)`: Feeds the `DATABASE TELEMETRY` table view.
   - `List<AlgorithmStats> getAggregatedStats()`: Computes multi-run SQL aggregates.

### SQL Aggregation & Statistical Telemetry

The SQL aggregation engine calculates algorithmic analytics directly via SQLite:

```sql
SELECT algorithm,
       COUNT(*) as total_runs,
       SUM(CASE WHEN path_found = 1 THEN 1 ELSE 0 END) as successful_runs,
       AVG(explored_count) as avg_explored,
       AVG(duration_ms) as avg_duration,
       MIN(path_length) as min_path
FROM execution_logs
GROUP BY algorithm
ORDER BY algorithm ASC;
```

---

## 7. System File I/O Engine

The `SystemFileManager` class provides comprehensive disk operations:

### ASCII Serialization & Native `.maze` File Format

Mazes are stored as human-readable, version-control-friendly ASCII text files:

```
# # # # # # #
# S . . . . #
# # # # # . #
# . . . # . #
# . # . # G #
# # # # # # #
```

- `#`: Solid Wall (`CellType.WALL`)
- `.`: Open Passage (`CellType.OPEN`)
- `S`: Start Position
- `G`: Goal Position

`MazeSerialization.toAscii()` formats the grid; `MazeSerialization.fromAscii()` parses it with strict dimensional bounds and validation checks.

### High-Resolution PNG Canvas Snapshots

Exporting live canvas states as PNG images is implemented using JavaFX Swing integration:
1. `canvas.snapshot(params, null)` captures an unscaled, antialiased `WritableImage` with the dark `#04070a` command-center background fill.
2. `SwingFXUtils.fromFXImage(snapshot, null)` converts the JavaFX image buffer into an AWT `BufferedImage`.
3. `ImageIO.write(bufferedImage, "png", file)` writes a compressed, lossless PNG to disk.

### RFC-4180 Benchmark CSV Telemetry Export

Benchmark runs across all 6 algorithms can be exported directly to standard CSV format:

```csv
Algorithm,Path_Found,Explored_Nodes,Frontier_Nodes,Path_Length,Execution_Duration_Ms
BFS,true,412,14,60,0.3850
DFS,true,188,9,84,0.1420
ASTAR,true,146,18,60,0.2980
DIJKSTRA,true,412,14,60,0.4120
GREEDY_BEST_FIRST,true,98,12,68,0.1210
BIDIRECTIONAL_BFS,true,174,22,60,0.2150
```

> [!NOTE] Numeric formatting strictly specifies `java.util.Locale.US` to prevent decimal comma replacement (e.g., `0,3850`) in European locales, guaranteeing universal CSV parser compatibility.

---

## 8. Command-Center UI/UX Design System

### 4-Tab Workflow Organization

The left sidebar is organized into 4 distinct, focused workspaces:
1. **`BUILD`**:
   - Preset buttons ($15\times15$, $31\times31$, $51\times51$).
   - Custom dimension fields with real-time odd-number validation.
   - Seed input and randomizer.
   - Generator buttons (Randomized DFS, Kruskal, Prim, Recursive Division).
   - Pedagogical Scenario loaders (Horseshoe Trap, Arena) and Braid Maze tool.
2. **`SOLVE`**:
   - 2-column algorithm toggle grid (BFS, DFS, A*, Dijkstra, Greedy, Bidirectional BFS).
   - Contextual educational algorithm intel card (Optimality badge, data structure).
   - Action button (`SOLVE & REPLAY`).
   - Playback control toolbar (`RESET`, `STEP`, `PLAY`, `PAUSE`).
   - Timeline seeker slider and speed slider ($1\times$ to $100\times$).
   - Radar Heatmap toggle.
   - Comprehensive benchmark button (`COMPARE ALL 6 ALGORITHMS`).
3. **`STUDIO`**:
   - Interactive canvas brush palette (Inspect, Wall, Passage, Start Pin, Goal Pin).
   - Canvas clear button.
   - ASCII copy to clipboard & PNG snapshot export.
4. **`STORAGE`**:
   - SQLite save field & action.
   - Interactive `savedMazesTable` with Load & Delete actions.
   - System File I/O (Open `.maze`, Save `.maze`, Export CSV).

### Persistent Execution Metrics HUD

Positioned directly beneath the tab bar, the Execution Metrics HUD is **permanently visible** across all tabs:
- `STATUS`: Green neon badge (`READY`, `SOLVED`, `NO PATH`).
- `DURATION`: Formatted in milliseconds (`0.00 ms`).
- `EXPLORED`: Total nodes evaluated.
- `FRONTIER`: Maximum frontier size.
- `PATH LENGTH`: Total solution steps.

### Axelar Dark Palette & CSS Tokens

```
+--------------------------------------------------------------------------+
| TOKEN NAME       | HEX CODE   | SEMANTIC APPLICATION                     |
+------------------+------------+------------------------------------------+
| Abyss            | #04070a    | Deepest canvas backdrop, open passages   |
| Carbon           | #090c0f    | Card surfaces, segmented control base    |
| Obsidian         | #0f1214    | Header, footer, input background, walls  |
| Charcoal         | #1a1d1f    | 1px structural borders, grid separators  |
| Steel            | #676f7a    | Muted labels, secondary telemetry text   |
| Snow             | #f0f5fa    | High-contrast body text, numeric values  |
| Signal Orange    | #ff6314    | Primary action CTA, final solution path  |
| Node Green       | #33ffac    | Start node pin, optimal status badge     |
| Node Magenta     | #ff2ad4    | Goal node pin, DFS algorithm accent      |
| Node Cyan        | #16c4ff    | Search frontier ring, A* accent          |
| Node Violet      | #5b76ff    | BFS algorithm accent                     |
| Deep Slate       | #1a2634    | Explored / closed cell overlay fill      |
+--------------------------------------------------------------------------+
```

---

## 9. Test Suite Architecture & Verification Strategy

MazeLab is protected by an automated test suite comprising **365 tests across 33 test classes**:

```
-------------------------------------------------------------------------------
TEST SUITE CLASSIFICATION & INVENTORY
-------------------------------------------------------------------------------
Package                          Test Classes    Test Count    Focus Area
-------------------------------------------------------------------------------
com.mazelab.model                2 classes       22 tests      Position & Maze
com.mazelab.generator            3 classes       28 tests      DFS, Prim, Kruskal, Seeds
com.mazelab.solver               7 classes       84 tests      Optimality, Boundary, Heuristics
com.mazelab.event                1 class         12 tests      Event order & state machine
com.mazelab.service              1 class         10 tests      Background concurrency
com.mazelab.db                   1 class         7 tests       SQLite JDBC & DAOs
com.mazelab.io                   1 class         4 tests       .maze, CSV, PNG export
com.mazelab.controller           5 classes       60 tests      FXML, Validation, Playback
com.mazelab.view                 6 classes       48 tests      Canvas math, geometry, CSS
com.mazelab.e2e                  1 class         9 tests       Taguchi L9 matrix
com.mazelab.adversarial (all)    5 classes       81 tests      Stress, extremes, null safety
-------------------------------------------------------------------------------
TOTAL                            33 classes      365 tests     100% Pass Rate
-------------------------------------------------------------------------------
```

### Headless JavaFX Bootstrapping

JavaFX components throw `IllegalStateException: Toolkit not initialized` if instantiated outside `Application.launch()`. MazeLab uses a thread-safe static bootstrapper in `JavaFxTestSupport`:

```java
public static synchronized void ensurePlatformInitialized() {
    if (!initialized) {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Platform already initialized
        }
        initialized = true;
    }
}
```

### Taguchi Combinatorial Matrix & Invariant Testing

To verify algorithm reliability across edge cases without testing all millions of combinations, MazeLab uses an orthogonal Taguchi $L_9(3^4)$ matrix testing:
- **Dimensions**: Small ($15\times15$), Medium ($31\times31$), Large ($51\times51$).
- **Generators**: DFS, Kruskal, Prim.
- **Algorithms**: BFS, DFS, A*, Dijkstra, Greedy, Bidirectional.
- **Topologies**: Standard spanning trees and braided loop graphs.

Every single run verifies the **Mathematical Invariant**:
$$\text{PathLength}(BFS) == \text{PathLength}(A^*) == \text{PathLength}(Dijkstra) == \text{PathLength}(Bidirectional) \le \text{PathLength}(DFS)$$

---

## 10. Summary & Quick Reference

| Command | Action |
|:---|:---|
| `.\mvnw.cmd clean test` | Runs the full 365-test verification suite |
| `.\mvnw.cmd clean javafx:run` | Launches the interactive desktop application |
| `.\mvnw.cmd clean package` | Compiles and builds `target/mazelab-1.0.0-SNAPSHOT.jar` |
| `.\run.bat` | Convenient one-click launcher for Windows |

---
*MazeLab — Engineered with precision in Java 17 & JavaFX.*
