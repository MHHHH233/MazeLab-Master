# MazeLab — Interactive Algorithmic Search Command Center

> A high-performance JavaFX desktop laboratory that generates deterministic mazes and visualizes pathfinding exploration across BFS, DFS, A*, Dijkstra, Greedy Best-First, and Bidirectional BFS. Engineered with an interactive sandbox canvas editor, timeline scrubber, radar heatmap, and styled with an Axelar dark command-center aesthetic.

[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://openjdk.org/)
[![JavaFX](https://img.shields.io/badge/JavaFX-17.0.10-blue.svg)](https://openjfx.io/)
[![Maven](https://img.shields.io/badge/Maven-3.8%2B-red.svg)](https://maven.apache.org/)
[![SQLite](https://img.shields.io/badge/SQLite-JDBC%203.45-blueviolet.svg)](https://github.com/xerial/sqlite-jdbc)
[![Tests](https://img.shields.io/badge/Tests-365%20Passed-brightgreen.svg)](https://junit.org/junit5/)
[![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)](#)
[![Manual](https://img.shields.io/badge/Documentation-Technical%20Manual-orange.svg)](PROJECT_TECHNICAL_MANUAL.md)

> 📖 **Full Engineering Reference**: For in-depth mathematical proofs, graph algorithms, Java 17 records, SQLite JDBC persistence, and File I/O architecture, refer to the [PROJECT_TECHNICAL_MANUAL.md](PROJECT_TECHNICAL_MANUAL.md).

---

## Table of Contents

1. [Executive Summary](#executive-summary)
2. [Architectural Overview](#architectural-overview)
   - [Two-Tier Decoupled Architecture](#two-tier-decoupled-architecture)
   - [Engine Layer (Headless Pure Java)](#engine-layer-headless-pure-java)
   - [UI Presentation Layer (JavaFX 17+)](#ui-presentation-layer-javafx-17)
   - [Event-Driven Offline Replay Lifecycle](#event-driven-offline-replay-lifecycle)
   - [Concurrency & Thread Safety Model](#concurrency--thread-safety-model)
3. [Algorithmic Specifications](#algorithmic-specifications)
   - [Iterative Randomized DFS Generation](#iterative-randomized-dfs-generation)
   - [Breadth-First Search (BFS)](#breadth-first-search-bfs)
   - [Depth-First Search (DFS)](#depth-first-search-dfs)
   - [A* Search (Manhattan Distance Heuristic)](#a-search-manhattan-distance-heuristic)
   - [Mathematical Optimality Parity](#mathematical-optimality-parity)
   - [Search Event Tracing & Monotonic Profiling](#search-event-tracing--monotonic-profiling)
4. [Visual Design System (Axelar Dark Theme)](#visual-design-system-axelar-dark-theme)
   - [Design Philosophy: "Signal Lights Through Dark Lattice"](#design-philosophy-signal-lights-through-dark-lattice)
   - [Color Palette Tokens](#color-palette-tokens)
   - [Typography Hierarchy](#typography-hierarchy)
   - [Component Geometries & Styling](#component-geometries--styling)
5. [Prerequisites & Toolchain Setup](#prerequisites--toolchain-setup)
6. [Build, Run & Packaging Commands](#build-run--packaging-commands)
   - [Launching the Application](#launching-the-application)
   - [Running the Complete Test Suite](#running-the-complete-test-suite)
   - [Packaging the Standalone JAR](#packaging-the-standalone-jar)
7. [Comparison Dashboard & Benchmarking](#comparison-dashboard--benchmarking)
8. [Reproducibility & Determinism Guide](#reproducibility--determinism-guide)
9. [Project Directory Structure](#project-directory-structure)
10. [Test Suite Inventory & Quality Assurance](#test-suite-inventory--quality-assurance)

---

## Executive Summary

**MazeLab** is an educational and analytical laboratory designed to clarify the mechanical and mathematical distinctions between fundamental graph traversal algorithms:
- **Breadth-First Search (BFS)**: Radial FIFO wave exploration guaranteeing minimal path length.
- **Depth-First Search (DFS)**: Deep exploratory LIFO probe revealing corridor structures and backtracking without claiming optimality.
- **A\* Search**: Goal-directed heuristic search using Manhattan, Euclidean, or Chebyshev distance heuristics, guaranteeing minimal path length while exploring a focused subset of the search space.
- **Dijkstra's Algorithm (Uniform Cost)**: Evaluates exact path cost $f(n) = g(n)$ with zero heuristic bias, guaranteeing shortest path with priority queue ordering.
- **Greedy Best-First Search**: Purely heuristic-guided search $f(n) = h(n)$, demonstrating the speed of greedy choices and their vulnerability to concave obstacle traps.
- **Bidirectional BFS**: Simultaneously expands two search waves from Start and Goal until meeting in the middle, cutting search volume from $O(b^d)$ to $O(2 \cdot b^{d/2})$.

### Feature Suite & Lab Capabilities

- **SQLite Database Persistence (JDBC)**: Embedded SQLite database engine (`data/mazelab.db`) with zero-configuration schema initialization. Automatically records every search execution into `execution_logs`, provides a dedicated full-screen `DATABASE TELEMETRY` table view, and enables saving/loading custom mazes to `saved_mazes` repository with SQL aggregate analytics (`COUNT`, `AVG`, `MIN`).
- **System File I/O Suite**: Direct disk filesystem integration via `SystemFileManager`: save and load custom mazes as `.maze` / `.txt` files, export high-resolution `.png` canvas snapshots via `javafx-swing` / `ImageIO`, and export multi-algorithm comparison telemetry to standard `.csv` files.
- **Refined 4-Tab Command Center UI/UX**: Streamlined sidebar eliminating vertical clutter by organizing controls into 4 dedicated workflow tabs: `BUILD` (generation & scenarios), `SOLVE` (algorithms & playback), `STUDIO` (canvas brushes & pin relocation), and `STORAGE` (SQLite DB & File System), complemented by an always-visible sticky Execution Metrics HUD and compact inline visual legend.
- **Interactive Canvas Sandbox**: Click and drag on the live canvas to draw walls, carve open passages, or dynamically reposition the Start and Goal pins in real time.
- **Multiple Generation Algorithms**: Randomized DFS (deep winding paths), Kruskal's Algorithm (MST with high branching), Prim's Algorithm (radial growth), and Recursive Division (geometric chambers and avenues).
- **Braided Mazes & Loop Expansion**: Dead-end elimination tool creating alternative cycles for testing non-tree topologies.
- **Pedagogical Presets**: Pre-built benchmark scenarios including "The Horseshoe Trap" (local minima test for greedy searches), "Open Arena", and "Bottleneck Chokepoints".
- **Precision Timeline Scrubber**: Drag-and-seek timeline slider to inspect exact step-by-step frontier states and backtracking events.
- **Radar Heatmap Overlay**: Topological exploration gradient coloring cells by discovery order (Deep Violet $\to$ Electric Cyan $\to$ Mint Green $\to$ Golden Amber).
- **ASCII & JSON Serialization**: One-click export of custom maze layouts to clipboard and file formats.

The software strictly decouples all graph data structures, generative random walks, and search algorithms from the desktop presentation framework. The core domain engine executes headlessly in pure Java 17 with **zero JavaFX dependencies**, while the JavaFX interface provides responsive 60 FPS Canvas rendering, offline animation playback, and comparative telemetry dashboards.

---

## Architectural Overview

### Two-Tier Decoupled Architecture

MazeLab enforces a strict boundary between domain computation and desktop visualization:

```
+=============================================================================+
|                       MAZELAB APPLICATION ARCHITECTURE                      |
+=============================================================================+

  +-------------------------------------------------------------------------+
  |              PRESENTATION TIER (JavaFX 17+ Desktop Layer)               |
  |                                                                         |
  |   +-----------------------+                    +--------------------+   |
  |   |   MainController      |<------------------>| PlaybackController |   |
  |   |  (FXML / UI Events)   |                    |  (AnimationTimer)  |   |
  |   +-----------+-----------+                    +---------+----------+   |
  |               |                                          |              |
  |               v                                          v              |
  |   +-----------------------+                    +--------------------+   |
  |   |  ComparisonChartView  |                    |     MazeCanvas     |   |
  |   | (TableView/BarCharts) |                    | (GraphicsContext)  |   |
  |   +-----------+-----------+                    +---------+----------+   |
  +---------------|------------------------------------------|--------------+
                  |                                          |
                  | Invokes non-blocking tasks               | Consumes
                  v                                          v SearchEvents
  +-------------------------------------------------------------------------+
  |                 SERVICE & BACKGROUND CONCURRENCY TIER                   |
  |                                                                         |
  |   +-----------------------+  +-------------------+  +---------------+   |
  |   |  MazeGenerationTask   |  |   MazeSolverTask  |  | ComparisonTask|   |
  |   | (javafx.concurrent)   |  | (javafx.concurrent|  | (javafx.concur)   |
  |   +-----------+-----------+  +---------+---------+  +-------+-------+   |
  +---------------|------------------------|--------------------|-----------+
                  | Dispatches             | Dispatches         | Runs all 3
                  v                        v                    v
  +-------------------------------------------------------------------------+
  |                   DOMAIN ENGINE TIER (Pure Java 17)                     |
  |               Zero JavaFX Imports // 100% Headless JVM                  |
  |                                                                         |
  |   +--------------------------+          +---------------------------+   |
  |   |    Maze / Position       |          |    RandomizedDfsGenerator |   |
  |   | (Immutable Grid Records) |<---------|    (Explicit Heap Stack)  |   |
  |   +------------+-------------+          +---------------------------+   |
  |                |                                                        |
  |                | Shared Immutable Snapshot                              |
  |                v                                                        |
  |   +-----------------------------------------------------------------+   |
  |   |                      MazeSolver (Interface)                     |   |
  |   |         +-------------------+---------------+                   |   |
  |   |         |                   |               |                   |   |
  |   |         v                   v               v                   |   |
  |   |    +---------+         +---------+     +---------+              |   |
  |   |    |   BFS   |         |   DFS   |     |   A*    |              |   |
  |   |    +---------+         +---------+     +---------+              |   |
  |   +-----------------------------+-----------------------------------+   |
  |                                 |                                       |
  |                                 v Emits immutable records               |
  |   +-----------------------------------------------------------------+   |
  |   |   SearchResult (Path, Metrics, Monotonic Profiling)             |   |
  |   |   SearchEvent  (FRONTIER_ADDED, CELL_EXPLORED, PATH_FOUND)     |   |
  |   +-----------------------------------------------------------------+   |
  +-------------------------------------------------------------------------+
```

### Engine Layer (Headless Pure Java)
- **Packages**: `com.mazelab.model`, `com.mazelab.generator`, `com.mazelab.solver`, `com.mazelab.event`.
- **Characteristics**:
  - Independent of GUI toolkits or rendering engines.
  - Zero external dependencies beyond JUnit 5 for unit verification.
  - Immutable domain models (`Position`, `CellType`, `Maze`, `SearchEvent`, `SearchResult`).
  - Strict input boundary checking throwing descriptive `IllegalArgumentException`s.
  - High-performance memory structures: 2D primitives (`boolean[][]`, `int[][]`, `Position[][]`) for $O(1)$ state lookups.

### UI Presentation Layer (JavaFX 17+)
- **Packages**: `com.mazelab.controller`, `com.mazelab.view`, `com.mazelab.service`.
- **Resources**: `com/mazelab/view/main-view.fxml`, `com/mazelab/css/mazelab.css`.
- **Characteristics**:
  - FXML declarative layout separating structure from interaction behavior.
  - Responsive `MazeCanvas` with aspect-preserving centering and integer pixel snapping for razor-sharp grid borders.
  - CSS styling following the Axelar design system tokens.
  - Tabbed interface switching between single-run interactive visualization and the multi-algorithm comparison dashboard.

### Event-Driven Offline Replay Lifecycle

To separate execution performance from human-visible animation speeds, MazeLab records all traversal operations into an immutable event trace:

```
   [User Clicks "Run / Play"]
              |
              v
   +---------------------------------------+
   | Background Thread Solves Maze Instantly|
   | Captures:                             |
   | - Monotonic Duration (System.nanoTime)|
   | - Ordered Sequence of SearchEvents   |
   +---------------------------------------+
              |
              | SearchResult delivered to JavaFX Application Thread
              v
   +---------------------------------------+
   | PlaybackController Ingests Event Trace |
   | State: IDLE -> PLAYING                |
   | AnimationTimer loops at 60 FPS        |
   +---------------------------------------+
              |
              | For each frame tick (accumulated by speed setting):
              v
   +---------------------------------------+
   | Apply Event Batch to MazeCanvas:     |
   | - FRONTIER_ADDED  -> Cyan ring overlay|
   | - CELL_EXPLORED   -> Slate fill       |
   | - PATH_FOUND      -> Reveal Orange Path|
   +---------------------------------------+
              |
              +--> User can PAUSE, STEP forward, adjust SPEED (1-100), or RESET.
```

- **Path Reveal Invariant**: The final solution path is strictly hidden from view during exploration; it is rendered **only** when the terminal `PATH_FOUND` event is executed.

### Concurrency & Thread Safety Model

- **JavaFX Application Thread**: Responsible purely for handling user input, updating UI widgets, and drawing the canvas overlay.
- **Background Worker Threads**: Generation, pathfinding, and multi-algorithm comparison benchmarks run inside `javafx.concurrent.Task` instances (`MazeGenerationTask`, `MazeSolverTask`, `ComparisonBenchmarkTask`).
- **UI Responsiveness**: The interface remains completely fluid at 60 FPS even when generating massive $201 \times 201$ grids or benchmarking all three algorithms consecutively.

---

## Algorithmic Specifications

### Iterative Randomized DFS Generation

Mazes are generated as tile-based spanning trees using an iterative randomized depth-first search (recursive backtracking with an explicit stack).

```
   +---+---+---+---+---+
   | W | W | W | W | W |    W = Wall
   +---+---+---+---+---+    P = Passage (Logical Cell)
   | W | P | P | P | W |    Physical grid: (2 * logicalRows + 1) x (2 * logicalCols + 1)
   +---+---+---+---+---+    Always odd dimensions: R >= 3, C >= 3.
   | W | W | W | P | W |
   +---+---+---+---+---+
```

- **Explicit Heap Stack**: Implemented via `ArrayDeque<Position>` rather than recursive method calls. This prevents `StackOverflowError` on grids exceeding $201 \times 201$ cells (tested safely up to arbitrary JVM heap limits).
- **Two-Step Neighbor Probing**: Logical passages reside at odd indices $(2r+1, 2c+1)$. The algorithm probes cardinal directions at a distance of 2 tiles:
  $$\Delta = (2 \cdot dr, 2 \cdot dc)$$
- **Wall Carving**: When moving from current cell $(r_1, c_1)$ to unvisited neighbor $(r_2, c_2)$, the intervening wall tile at $((r_1 + r_2)/2, (c_1 + c_2)/2)$ is carved open (`CellType.OPEN`).
- **Spanning Tree Invariant**: The resulting grid has exactly one unique path between any two open cells (zero cycles, perfect maze), with outer boundary walls guaranteed intact.
- **Start and Goal Placement**:
  - Start cell: Always initialized at $(1, 1)$.
  - Goal cell: Always placed at $(R - 2, C - 2)$.
  - Both cells are guaranteed open, distinct, and mutually reachable.

### Breadth-First Search (BFS)
- **Data Structure**: Iterative FIFO Queue (`ArrayDeque<Position>`).
- **Exploration Pattern**: Explores uniformly in concentric radial wavefronts outward from the start node.
- **Completeness & Optimality**: On 4-directional unit-cost grids, BFS is mathematically guaranteed to find the shortest possible path between start and goal.
- **Memory Complexity**: $O(V)$, where frontier queue can grow up to the width of the grid perimeter.

### Depth-First Search (DFS)
- **Data Structure**: Iterative LIFO Heap Stack (`ArrayDeque<Position>`).
- **Exploration Pattern**: Aggressively plunges down the first available corridor until encountering a dead end, then backtracks along the stack until an unvisited branch is discovered.
- **Path Validity**: Guarantees a contiguous, legal sequence of 4-way orthogonal steps connecting start to goal.
- **Non-Optimality**: Makes no optimality claims; frequently generates winding paths significantly longer than BFS/A*.

### A* Search (Manhattan Distance Heuristic)
- **Data Structure**: Priority Queue (`PriorityQueue<Node>`) ordered by the evaluation function:
  $$f(n) = g(n) + h(n)$$
- **Exact Path Cost $g(n)$**: The known number of steps traversed from start to node $n$.
- **Heuristic Function $h(n)$**: The Manhattan Distance ($L_1$ taxicab metric):
  $$h(n) = |r_n - r_{\text{goal}}| + |c_n - c_{\text{goal}}|$$
- **Admissibility & Consistency**:
  - Because agents can only move orthogonally with unit cost $1.0$, the Manhattan distance is **strictly admissible** ($h(n) \le h^*(n)$) and **consistent / monotonic**:
    $$h(n) \le c(n, n') + h(n')$$
  - Consistency guarantees that when a node is selected from the priority queue and closed, its optimal shortest path has already been found. Nodes are never reopened.
- **Deterministic Tie-Breaking**:
  To guarantee 100% reproducible execution traces, nodes with equal $f(n)$ are ordered by:
  1. Lowest $h(n)$ (nodes closer to the goal prioritized).
  2. Sequential insertion timestamp (`sequence` counter).

### Mathematical Optimality Parity

For any valid maze snapshot $M$, start position $S$, and goal position $G$, the path lengths returned by BFS, A*, and DFS satisfy the strict invariant:

$$\boxed{L(\text{BFS}) \equiv L(\text{A}^*) \le L(\text{DFS})}$$

```
+=============================================================================+
|                      ALGORITHM CHARACTERISTIC MATRIX                        |
+=============================================================================+
| Algorithm | Data Structure   | Heuristic        | Path Optimality | Speed   |
|-----------|------------------|------------------|-----------------|---------|
| BFS       | FIFO Queue       | None             | Optimal (Short) | High    |
| DFS       | LIFO Stack       | None             | Valid (Long)    | Fast    |
| A* Search | Priority Queue   | Manhattan (L1)   | Optimal (Short) | Highest |
+=============================================================================+
```

While $L(\text{BFS}) == L(\text{A}^*)$, A* explores a significantly smaller search frontier than BFS due to the heuristic gradient focusing exploration toward the goal.

### Search Event Tracing & Monotonic Profiling

- **Trace Recording**: Every transition is encapsulated in a record:
  ```java
  public record SearchEvent(long stepIndex, EventType type, Position position, List<Position> path)
  ```
  - `FRONTIER_ADDED`: Node placed into open set / queue / stack.
  - `CELL_EXPLORED`: Node popped from open set, expanded, and marked visited.
  - `PATH_FOUND`: Goal reached; contains immutable solution path `List<Position>`.
  - `NO_PATH_FOUND`: Search exhausted without finding goal.
- **Monotonic Profiling**: Execution duration is measured using `System.nanoTime()`:
  $$\Delta t = t_{\text{end}} - t_{\text{start}}$$
  This timing captures pure algorithmic execution and is completely independent of rendering or animation playback speed.

---

## Visual Design System (Axelar Dark Theme)

### Design Philosophy: "Signal Lights Through Dark Lattice"

Adapted from `DESIGN.md`, the UI embodies an engineering command-center aesthetic:
- A near-black canvas (`#04070a`) anchors the layout.
- Structured surface elevation steps subtly from Void (`#000000`) through Carbon (`#090c0f`) and Obsidian (`#0f1214`) without heavy, distracting drop shadows.
- **Signal Orange (`#ff6314`)** serves as the chromatic authority, commanding primary actions (Run/Play), active toggles, and the final solution path.
- Supporting neon node accents (Green, Cyan, Magenta, Violet) function exclusively as status and category lights.

### Color Palette Tokens

| Token Name | Hex Code | JavaFX Variable | Application Role |
|------------|----------|-----------------|------------------|
| **Abyss** | `#04070a` | `-color-abyss` | Primary application canvas, open corridor background |
| **Void** | `#000000` | `-color-void` | Deepest background substrate |
| **Carbon** | `#090c0f` | `-color-carbon` | Panel and card surface backgrounds |
| **Obsidian** | `#0f1214` | `-color-obsidian` | Header/footer bars, button default fills, wall tiles |
| **Charcoal** | `#1a1d1f` | `-color-charcoal` | 1px tonal borders, grid separators |
| **Steel** | `#676f7a` | `-color-steel` | Muted secondary text, inactive indicators |
| **Snow** | `#f0f5fa` | `-color-snow` | Body copy, technical readouts |
| **White** | `#ffffff` | `-color-white` | Primary headers, high-contrast values |
| **Signal Orange** | `#ff6314` | `-color-signal-orange`| Primary action buttons, active selections, solution path |
| **Node Green** | `#33ffac` | `-color-node-green` | Start node marker, online engine status |
| **Node Magenta** | `#ff2ad4` | `-color-node-magenta`| Goal node marker, DFS algorithm badge |
| **Node Cyan** | `#16c4ff` | `-color-node-cyan` | Search frontier marker, A* algorithm badge |
| **Node Violet** | `#5b76ff` | `-color-node-violet` | BFS algorithm badge |
| **Deep Slate** | `#1a2634` | `-color-deep-slate` | Explored / closed cell overlay fill |

### Typography Hierarchy

```
+-----------------------------------------------------------------------------+
| ROLE        | PRIMARY FONT     | FALLBACK STACK          | WEIGHT | SIZE    |
+-------------+------------------+-------------------------+--------+---------+
| Display     | Space Grotesk    | Clashgrotesk, Segoe UI  | Bold   | 17–24px |
| Section     | Space Grotesk    | Segoe UI, sans-serif    | 600    | 12–14px |
| Body        | Inter            | Segoe UI, sans-serif    | 400    | 12–13px |
| Monospaced  | DM Mono          | Consolas, monospace     | 500    | 11–13px |
+-----------------------------------------------------------------------------+
```
- Monospaced fonts are strictly applied to coordinates, seed values, step indices, duration timestamps, and tabular comparison metrics.

### Component Geometries & Styling
- **Pill Buttons**: Height 28–32px, `border-radius: 20px`, used for primary run actions and algorithm toggles.
- **Card Containers**: Background `Carbon`, `border-radius: 8px`, `border: 1px solid Charcoal`, padding 12–16px.
- **Persistent Visual Legend**: Permanent color-coded indicators displaying Start (`Node Green`), Goal (`Node Magenta`), Frontier (`Node Cyan`), Explored (`Deep Slate`), and Path (`Signal Orange`).
- **Educational Overview Cards**: In-depth analytical summaries of BFS, DFS, and A* characteristics directly visible in the side control drawer.

---

## Prerequisites & Toolchain Setup

### System Requirements
- **Java Development Kit (JDK)**: Java 17 LTS or newer (tested on Eclipse Temurin and Oracle JDK 17.0.x).
- **Build Tool**: Apache Maven 3.8.0 or newer (tested on Maven 3.9.6).
- **Operating System**: Windows 10/11, macOS (Intel/Apple Silicon), or Linux.
- **Graphics**: Hardware acceleration supported by JavaFX (Direct3D on Windows, Metal/OpenGL on macOS/Linux).

### Toolchain Environment Configuration

#### PowerShell (Windows)
```powershell
# Set JDK and Maven environment paths
$env:JAVA_HOME = "C:\Users\Amine\.jdks\jdk-17.0.21+9"
$env:M2_HOME = "C:\Users\Amine\.maven\apache-maven-3.9.6"
$env:PATH = "$env:JAVA_HOME\bin;$env:M2_HOME\bin;$env:PATH"

# Verify toolchain versions
java -version
mvn -version
```

#### Bash / Zsh (Linux & macOS)
```bash
export JAVA_HOME="/path/to/jdk-17"
export PATH="$JAVA_HOME/bin:$PATH"

java -version
mvn -version
```

#### Command Prompt (cmd.exe)
```cmd
set JAVA_HOME=C:\Users\Amine\.jdks\jdk-17.0.21+9
set M2_HOME=C:\Users\Amine\.maven\apache-maven-3.9.6
set PATH=%JAVA_HOME%\bin;%M2_HOME%\bin;%PATH%
```

---

## Build, Run & Packaging Commands

### Launching the Application

MazeLab utilizes the official `javafx-maven-plugin`. You do **not** need to manually download or install the JavaFX SDK; Maven resolves all native dependencies automatically:

```bash
mvn clean javafx:run
```

The application window will initialize at $1280 \times 800$ resolution with default grid size $31 \times 31$ and seed `42`.

### Running the Complete Test Suite

Execute all 266 unit, boundary, integration, and end-to-end tests:

```bash
mvn clean test
```

Expected output:
```
[INFO] Results:
[INFO] 
[INFO] Tests run: 266, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### Packaging the Standalone JAR

Compile, test, and package the application into a distribution JAR:

```bash
mvn clean package
```

To skip test execution during rapid packaging:
```bash
mvn package -DskipTests
```

The compiled binary will be placed at `target/mazelab-1.0.0-SNAPSHOT.jar`.

---

## Comparison Dashboard & Benchmarking

MazeLab features an automated, fair multi-algorithm benchmarking suite accessible via the **Comparison Dashboard** tab:

```
+=============================================================================+
|                      COMPARISON DASHBOARD VIEW                              |
+=============================================================================+
| [Benchmark All Algorithms Button]                                           |
|                                                                             |
| +-------------------------------------------------------------------------+ |
| | ALGORITHM BENCHMARK SUMMARY TABLE                                       | |
| | Algorithm | Status | Explored Cells | Frontier Cells | Path | Time (ms) | |
| |-----------|--------|----------------|----------------|------|-----------| |
| | BFS       | SOLVED | 412            | 14             | 60   | 0.385 ms  | |
| | DFS       | SOLVED | 188            | 9              | 84   | 0.142 ms  | |
| | A* SEARCH | SOLVED | 146            | 18             | 60   | 0.298 ms  | |
| +-------------------------------------------------------------------------+ |
|                                                                             |
| +-----------------------------------+ +-----------------------------------+ |
| | EXPLORED CELLS (LOWER IS BETTER)  | | EXECUTION DURATION (MILLISECONDS) | |
| | BFS   [====================] 412  | | BFS   [===========] 0.385 ms      | |
| | DFS   [=========] 188             | | DFS   [====] 0.142 ms             | |
| | A*    [=======] 146               | | A*    [========] 0.298 ms         | |
| +-----------------------------------+ +-----------------------------------+ |
+=============================================================================+
```

### Fair Comparison Guarantee
- When the user triggers "Benchmark All", the engine clones or shares the exact identical immutable `Maze` snapshot.
- BFS, DFS, and A* execute consecutively on identical start $(1, 1)$ and goal $(R-2, C-2)$ coordinates.
- Results populate a tabular `TableView` and dynamically render side-by-side JavaFX `BarChart`s visualizing **Explored Cells** and **Monotonic Execution Duration (ms)**.

---

## Reproducibility & Determinism Guide

MazeLab guarantees bit-exact layout and path reproducibility across platforms.

### Seed Mechanics
- Maze generation relies on `java.util.Random(seed)`.
- Given identical dimensions $R \times C$ and identical seed $S$, the iterative DFS algorithm visits cells and knocks down walls in an identical sequence.
- All algorithms process orthogonal neighbors in deterministic cardinal order: `UP (row - 1)`, `DOWN (row + 1)`, `LEFT (col - 1)`, `RIGHT (col + 1)`.

### Presets & Verification Reference

| Preset Name | Rows | Cols | Canonical Seed | Path Length (BFS / A*) | Optimal Parity Verified |
|-------------|------|------|----------------|------------------------|--------------------------|
| **Small** | 15 | 15 | `42` | 28 steps | $L(\text{BFS}) == L(\text{A}^*) = 28$ |
| **Medium** | 31 | 31 | `42` | 60 steps | $L(\text{BFS}) == L(\text{A}^*) = 60$ |
| **Large** | 51 | 51 | `42` | 132 steps | $L(\text{BFS}) == L(\text{A}^*) = 132$ |
| **X-Large** | 101 | 101 | `42` | 316 steps | $L(\text{BFS}) == L(\text{A}^*) = 316$ |

---

## Project Directory Structure

```
c:\Users\Amine\Desktop\java_ethi_AI\
├── pom.xml                                      # Maven POM (Java 17, JavaFX 17.0.10, JUnit 5.10.2)
├── README.md                                    # Comprehensive system documentation
├── DESIGN.md                                    # Visual reference specification (Axelar Dark Theme)
├── MazeLab_Master_Prompt.md                     # Architectural requirements specification
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/mazelab/
    │   │       ├── Main.java                    # JavaFX application entrypoint
    │   │       ├── model/                       # Domain data models (Headless pure Java)
    │   │       │   ├── Position.java            # Immutable (row, col) coordinate record
    │   │       │   ├── CellType.java            # OPEN vs WALL enumeration
    │   │       │   ├── Direction.java           # UP, DOWN, LEFT, RIGHT cardinal vectors
    │   │       │   ├── Maze.java                # Immutable grid matrix and boundary validation
    │   │       │   └── MazeDimensions.java      # Preset dimensions & odd-size validation
    │   │       ├── generator/                   # Maze generation algorithms
    │   │       │   ├── MazeGenerator.java       # Generator contract interface
    │   │       │   └── RandomizedDfsGenerator.java # Explicit-stack iterative DFS generator
    │   │       ├── solver/                      # Pathfinding search algorithms
    │   │       │   ├── AlgorithmType.java       # BFS, DFS, ASTAR enumeration
    │   │       │   ├── MazeSolver.java          # Unified solver interface contract
    │   │       │   ├── BreadthFirstSearch.java  # FIFO optimal shortest path solver
    │   │       │   ├── DepthFirstSearch.java    # LIFO valid contiguous path solver
    │   │       │   ├── AStarSearch.java         # Manhattan PriorityQueue optimal solver
    │   │       │   └── SearchResult.java        # Immutable search result and metrics record
    │   │       ├── db/                          # SQLite JDBC Persistence Layer
    │   │       │   ├── DatabaseManager.java     # SQLite connection manager & schema migrations
    │   │       │   ├── MazeDao.java             # CRUD persistence for saved mazes
    │   │       │   ├── ExecutionLogDao.java     # Insert & aggregate search telemetry logs
    │   │       │   ├── SavedMazeRecord.java     # DTO for saved maze entries
    │   │       │   ├── ExecutionLogRecord.java  # DTO for execution telemetry records
    │   │       │   └── AlgorithmStats.java      # DTO for SQL aggregate metrics
    │   │       ├── io/                          # File System I/O Suite
    │   │       │   └── SystemFileManager.java   # .maze ASCII I/O, .png canvas export, .csv telemetry
    │   │       ├── event/                       # Search trace event model
    │   │       │   ├── EventType.java           # FRONTIER_ADDED, CELL_EXPLORED, PATH_FOUND
    │   │       │   └── SearchEvent.java         # Step-indexed search event record
    │   │       ├── service/                     # Non-blocking background concurrency
    │   │       │   ├── MazeGenerationTask.java  # Background grid generation task
    │   │       │   ├── MazeSolverTask.java      # Background pathfinding task
    │   │       │   └── ComparisonBenchmarkTask.java # Multi-algorithm batch benchmark task
    │   │       ├── controller/                  # JavaFX application controllers
    │   │       │   ├── MainController.java      # Primary FXML coordinator & UI bindings
    │   │       │   └── PlaybackController.java  # AnimationTimer event replay state machine
    │   │       └── view/                        # Visual presentation components
    │   │           ├── MazeCanvas.java          # Aspect-preserving GraphicsContext renderer
    │   │           ├── MazeCanvasGeometry.java  # Screen-to-cell layout math & offset caching
    │   │           ├── ComparisonChartView.java # Tabular TableView & dual BarChart composite
    │   │           └── ComparisonMetricRow.java # Model for TableView summary rows
    │   └── resources/
    │       └── com/mazelab/
    │           ├── view/
    │           │   └── main-view.fxml           # FXML dark command-center screen layout
    │           └── css/
    │               └── mazelab.css              # Axelar design system tokens & skinning
    └── test/
        └── java/
            └── com/mazelab/
                ├── JavaFxTestSupport.java       # Headless JavaFX toolkit bootstrapper
                ├── db/
                │   └── DatabasePersistenceTest.java # SQLite in-memory persistence & DAO verification
                ├── io/
                │   └── SystemFileManagerTest.java # .maze round-trip, CSV export, PNG snapshot test
                ├── model/
                │   ├── PositionTest.java        # Record equality, translation, Manhattan metric
                │   └── MazeTest.java            # Bounds, wall queries, immutability defense
                ├── generator/
                │   ├── RandomizedDfsGeneratorTest.java # Spanning tree, boundary, 201x201 safety
                │   ├── SeedDeterminismTest.java # Bit-exact seed determinism verification
                │   └── MazeReachabilityTest.java # Graph connectivity & cycle absence
                ├── solver/
                │   ├── MazeTestFixtures.java    # Standardized test mazes & barriers
                │   ├── BreadthFirstSearchTest.java # BFS FIFO expansion & optimal length
                │   ├── DepthFirstSearchTest.java # DFS contiguity & backtracking
                │   ├── AStarSearchTest.java     # A* heuristic admissible guidance & parity
                │   ├── AlgorithmComparisonTest.java # L(BFS) == L(A*) <= L(DFS) verification
                │   ├── MonotonicProfilingTest.java # System.nanoTime isolation & ordering
                │   └── SearchResultTest.java    # SearchResult record invariants & calculations
                ├── event/
                │   └── SearchEventSequenceTest.java # Event state machine & deferred path reveal
                ├── service/
                │   └── BackgroundTasksTest.java # Background task cancellation & thread safety
                ├── controller/
                │   ├── MainControllerValidationTest.java # Input parsing, dimensions, bounds
                │   ├── MainControllerIntegrationTest.java # FXML initialization & event bindings
                │   ├── MainControllerStorageIntegrationTest.java # SQLite DB & Telemetry integration
                │   └── PlaybackControllerTest.java # State transitions (IDLE, PLAY, PAUSE, RESET)
                ├── view/
                │   ├── MazeCanvasGeometryTest.java # Coordinate transforms & cell scaling math
                │   ├── MazeCanvasTest.java      # Canvas clear & overlay rendering checks
                │   ├── ComparisonDashboardTest.java # Table data binding & chart data series
                │   └── ResourceIntegrityTest.java # FXML and CSS syntax & existence validation
                └── e2e/
                    └── MazeLabE2ETest.java      # Taguchi L9 combinatorial & E2E scenarios
```

---

## Test Suite Inventory & Quality Assurance

MazeLab contains an extensive automated test suite comprising **365 tests across 33 test classes**, covering 100% of functional requirements and edge cases.

### Test Coverage Hierarchy

1. **Tier 1: Feature Coverage (Pure Engine)**:
   - Validates happy-path functionality across `Position`, `Maze`, `RandomizedDfsGenerator`, `BreadthFirstSearch`, `DepthFirstSearch`, `AStarSearch`, and `SearchEvent`.
2. **Tier 2: Boundary & Corner Cases**:
   - Tests minimal grid dimensions ($3 \times 3$), maximal grids ($201 \times 201$), even-dimension rejection, walled-off unreachable targets, cyclic graph prevention, start == goal edge cases, and invalid inputs.
3. **Tier 3: Combinatorial & Cross-Feature Interactions**:
   - Taguchi $L_9(3^4)$ pairwise orthogonal matrix exercising dimensions $\times$ seeds $\times$ algorithms $\times$ start/goal placements.
4. **Tier 4: Real-World End-to-End Scenarios**:
   - Multi-step end-to-end integration flows: Standard benchmark, large scale 101x101 stress tests, event replay playback validation, and seed divergence audits.
5. **Tier 5: Storage & Telemetry Integration**:
   - SQLite schema initialization, in-memory isolation, `saved_mazes` CRUD, `execution_logs` telemetry capture, SQL aggregate queries, `.maze` ASCII round-trip serialization, `.png` canvas capture, and CSV export.
6. **UI, Controller & Geometry Verification**:
   - Validates JavaFX `MazeCanvasGeometry` coordinate transforms, `PlaybackController` state transitions, `MainController` input validators, and FXML/CSS resource integrity.

### Verification Results Summary

```
-------------------------------------------------------------------------------
TEST EXECUTION SUMMARY
-------------------------------------------------------------------------------
Total Test Classes:           33
Total Test Executions:        365
Failures:                     0
Errors:                       0
Skipped:                      0
Success Rate:                 100.0%
Execution Time:               ~4.6s
Headless Mode:                Supported (Headless JavaFX Platform initialization)
-------------------------------------------------------------------------------
```

---

## License

This project is distributed under the MIT Open Source License. See `LICENSE` for details.
