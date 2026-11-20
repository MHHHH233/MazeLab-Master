# MazeLab — Master Development Prompt

> Use this document as the main project brief for an AI coding assistant or development team.  
> The accompanying `DESIGN.md` is a **visual-style reference only**. It describes the look and feel to adapt; it is not a source of MazeLab features, branding, copy, or business logic.

---

## 1. Your Role

Act as a senior Java desktop application engineer, JavaFX UI developer, and software architect. Build **MazeLab**, a polished desktop application that generates random mazes and visualizes how different pathfinding algorithms explore and solve them.

Work as an implementation partner, not just an adviser. Inspect the existing project before changing it, preserve useful work, implement features in coherent stages, and keep the application buildable after each stage. Do not stop at mockups, pseudocode, or empty placeholder screens. Deliver working functionality.

When a requirement is ambiguous, choose the simplest robust implementation that fits this brief and document the decision. Do not add unrelated features or unnecessary frameworks.

## 2. Project Overview

MazeLab has two main layers:

1. **Maze engine:** generates mazes, represents the grid, runs search algorithms, records search events, and calculates benchmark metrics.
2. **JavaFX desktop interface:** renders the maze, lets the user configure and control simulations, animates algorithm exploration, and compares results.

The main educational purpose is to make the differences between **Breadth-First Search (BFS)**, **Depth-First Search (DFS)**, and **A\*** easy to see and understand.

The application must allow the algorithms to run against the **same generated maze, start cell, and goal cell** so their results can be compared fairly.

## 3. Technology and Build Requirements

Use the following technology choices unless the existing project already has a compatible equivalent:

- **Language:** Java 17 or newer. Use Java 17-compatible language features as the baseline.
- **Build and dependency management:** Apache Maven.
- **Desktop UI:** JavaFX.
- **UI layout:** FXML for screen structure where it improves separation; Java controllers for interaction and coordination.
- **Styling:** JavaFX CSS. Do not use web CSS frameworks or a web frontend stack.
- **Maze rendering:** JavaFX `Canvas` and `GraphicsContext`.
- **Animation:** JavaFX `Timeline` or `AnimationTimer` for event playback.
- **Charts:** JavaFX `BarChart` and `LineChart` where comparison charts are useful.
- **Testing:** JUnit 5.

Configure JavaFX through Maven dependencies and the official JavaFX Maven plugin. The project should launch through Maven, for example:

```bash
mvn clean javafx:run
```

Use compatible stable dependency and plugin versions, keep versions centralized in `pom.xml` properties where practical, and document any platform-specific JavaFX setup. Do not ask the user to manually download JavaFX SDK files when Maven can resolve the dependencies.

## 4. Visual Design Reference — Read `DESIGN.md`

Before building the UI, read the supplied `DESIGN.md` file in the project root. Use it only to understand and adapt the visual language:

- Dark, near-black application canvas.
- Subtle tonal surface hierarchy rather than heavy shadows.
- A vivid orange accent for primary actions and active selections.
- Small secondary accent colors for status indicators only.
- Geometric, engineering-oriented headings; readable body typography; monospaced technical labels.
- Thin borders, restrained rounded corners, deliberate spacing, and a clean command-center atmosphere.
- Minimal decorative imagery; prioritize useful interface information and the maze itself.

### Adapt the reference to MazeLab

The reference describes another product. Do **not** copy its brand name, crypto terminology, partner sections, marketing claims, sample text, or unrelated components. Do not reproduce its page structure literally. Translate its visual principles into a functional maze-visualization desktop application.

Suggested adaptation:

- Use the near-black background and layered dark surfaces for the application shell, panels, and cards.
- Use the orange accent for the main Run/Play action, selected algorithm, focus, and important active states.
- Use restrained green, cyan, violet, and magenta accents for maze/simulation statuses or algorithm identity. Keep these colors semantically consistent and provide a legend.
- Use a geometric sans-serif for titles, a readable sans-serif for explanatory text, and a monospaced font for seeds, coordinates, metrics, and technical labels. Use sensible system-font fallbacks if the named fonts are unavailable.
- Keep cards and panels visually quiet so the maze remains the main visual focus.
- Make the design responsive to window resizing and practical at common desktop resolutions.

Do not use large decorative gradients, excessive glows, heavy shadows, or bright accent colors across whole screens. Preserve readability and contrast. The maze must remain visually clear even when many cells are displayed.

## 5. Core Maze Engine

The engine must be independent of JavaFX. It should be possible to generate mazes and run all algorithms in unit tests without starting the UI toolkit.

### 5.1 Grid representation

Represent the maze as a rectangular grid of cells. A cell is either:

- **Wall:** cannot be entered by a search algorithm.
- **Open:** may be traversed by a search algorithm.

Use a clear model such as `Maze`, `Cell`, and/or a compact grid representation. Choose a representation that is straightforward to test and efficient to render. Define coordinate conventions consistently (row/column or x/y) and document them.

For the generated perfect-maze layout, use a grid representation that allows corridors and walls between logical maze cells. Ensure the solver sees only valid traversable cells and that movement rules are consistent throughout the engine and UI.

### 5.2 Randomized depth-first maze generation

Generate mazes using an iterative randomized depth-first walk (recursive-backtracking algorithm):

1. Start from a valid logical cell and mark it visited.
2. Find its unvisited logical neighbors two grid positions away.
3. Randomly select one available neighbor.
4. Open the wall between the current cell and the selected neighbor.
5. Move to the selected neighbor and mark it visited.
6. If there are no unvisited neighbors, backtrack using an explicit stack.
7. Continue until all logical cells have been visited.

Requirements:

- Use an explicit stack, not recursive calls, to avoid call-stack overflow on large mazes.
- Use a seeded random-number generator. The same dimensions and seed must reproduce the same maze.
- Validate dimensions and prevent invalid or unusably small configurations.
- Ensure the generated maze has a valid connection between its open logical cells.
- Keep generation deterministic for a given seed and generator implementation.

### 5.3 Start and goal

Provide a clear start cell and goal cell. They must always be open and reachable in a successfully generated maze. Choose sensible defaults, such as opposite corners of the logical maze, while keeping the model flexible enough to support user selection later.

If the user can move start or goal markers through the UI, validate that the chosen cells are open and distinct. Changing the maze, seed, dimensions, start, or goal must invalidate previous solver results and animations.

## 6. Search Algorithm Requirements

Define a shared solver interface. Each algorithm receives the same maze, start cell, and goal cell, and returns a consistent result containing at least:

- Whether a path was found.
- The final path, ordered from start to goal.
- The cells explored, in exploration order.
- The ordered sequence of animation events.
- Execution duration measured by the engine, excluding animation playback.
- Useful metrics such as explored-cell count and path length.

Use a consistent four-direction movement policy (up, down, left, right). Unless deliberately documented otherwise, all moves have equal cost.

### 6.1 Breadth-First Search (BFS)

- Use a FIFO queue.
- Begin at the start cell.
- Visit reachable open neighbors that have not already been discovered.
- Add newly discovered cells to the back of the queue.
- Store each discovered cell's parent so the final path can be reconstructed.
- Stop when the goal is reached or the frontier becomes empty.
- With equal-cost four-direction movement, BFS must return a shortest path.

### 6.2 Depth-First Search (DFS)

- Use a LIFO stack or an equivalent iterative depth-first traversal.
- Explore one branch deeply before backtracking to alternatives.
- Track visited/discovered cells and store parents for path reconstruction.
- Return a valid path when the goal is reachable.
- Do **not** promise that the DFS path is shortest.
- Keep neighbor ordering deterministic for a given implementation so results are reproducible when the maze and traversal configuration are unchanged.

### 6.3 A* Search

- Use a priority queue ordered by `f = g + h`.
- `g` is the known path cost from the start to the current cell.
- `h` is the Manhattan-distance heuristic: `abs(row - goalRow) + abs(col - goalCol)`.
- Four-direction movement and equal step costs make Manhattan distance admissible and consistent.
- Maintain the best known `g` value for each cell and update its parent when a better route is found.
- Skip stale priority-queue entries when they are removed from the queue.
- Reconstruct the final path through parent links.
- A* must return a shortest path under the stated movement and cost rules.

### 6.4 Fair comparison

BFS, DFS, and A* must run on the exact same maze instance or immutable maze snapshot, with identical start and goal cells. Do not regenerate the maze between algorithm runs during a comparison.

Show the important distinction clearly:

- BFS: shortest path, often explores many cells.
- DFS: valid path, not necessarily shortest.
- A*: shortest path, often explores fewer cells by using the heuristic.

Do not hard-code or fabricate performance claims. Display the measurements produced by actual runs.

## 7. Search Events and Animation Playback

Do not implement animation by slowing down the search algorithm itself. The engine should execute each algorithm normally, record events in order, and return those events to the UI for playback.

Define a typed event model, for example:

- `CELL_DISCOVERED` or `FRONTIER_ADDED`: a cell has been added to the algorithm's frontier.
- `CELL_EXPLORED`: a cell has been removed from the frontier and processed.
- `PATH_FOUND`: the final path has been reconstructed.
- Optionally, `SEARCH_FINISHED` or `NO_PATH_FOUND` for explicit completion states.

Each event should carry enough information for the UI to update the correct cell and, where useful, identify the algorithm or sequence index. Prefer typed event classes/enums over loosely structured strings.

Playback requirements:

- Run the solver once and retain its ordered event list.
- Animate the recorded events using JavaFX `Timeline` or `AnimationTimer`.
- Provide Play, Pause, Step Forward, and Reset controls.
- Provide a speed slider or equivalent control that changes the number of events played per unit of time.
- Support restarting playback without rerunning the solver when the maze and settings are unchanged.
- When the maze, start, goal, or selected solver configuration changes, clear or invalidate old playback data.
- Prevent multiple simultaneous playback loops.
- Keep all JavaFX scene-graph and Canvas updates on the JavaFX Application Thread.
- Avoid freezing the UI during generation, solving, or large benchmark runs. Use background JavaFX `Task`/`Service` or an executor for engine work when needed, then safely publish results to the UI thread.

The animation should accurately reflect the recorded event order. The final path should appear only when the path-found stage is played, not prematurely before the exploration animation.

## 8. JavaFX Interface Requirements

Create a polished, usable desktop interface. The exact layout may be refined during implementation, but include the following functional areas.

### 8.1 Application shell

- Application title and MazeLab identity.
- A compact top navigation/header area or equivalent section navigation.
- A clear primary workspace centered around the maze canvas.
- Distinct panels for configuration, playback controls, legend, and metrics.
- A status area for the current operation and completion state.

### 8.2 Maze workspace

- Render the maze using JavaFX `Canvas` and `GraphicsContext`.
- Draw walls and open cells distinctly.
- Render start and goal markers with clear, persistent visual priority.
- Render frontier/discovered cells, explored cells, and final path using a consistent color legend.
- Ensure the final path remains distinguishable from the explored area.
- Scale cell size to fit the available canvas while preserving the grid's proportions.
- Handle window resizing without distorting the maze.
- Keep drawing efficient for larger grids. Prefer redrawing only changed areas when practical; a full redraw is acceptable when it is simpler and demonstrably performs well.
- Keep the canvas rendering code separate from solver logic.

### 8.3 Configuration controls

Provide controls for:

- Maze width and height or a small set of useful grid-size presets.
- Random seed, including a way to generate a new seed.
- Maze generation/regeneration.
- Algorithm selection: BFS, DFS, and A*.
- Start/goal configuration if supported by the chosen UI design.

Validate input and show useful error messages. Do not silently accept invalid dimensions or malformed seeds.

### 8.4 Playback controls

Provide:

- Run / Play.
- Pause.
- Step Forward.
- Reset / Replay from the beginning.
- Playback speed slider with a visible indication of the selected speed.

Disable or adapt controls when an action is not valid (for example, when there are no solver events to play). Give the user clear feedback rather than allowing confusing states.

### 8.5 Metrics and comparison

Display real metrics for each completed run, such as:

- Algorithm name.
- Execution time in a readable unit.
- Number of explored cells.
- Number of discovered/frontier cells, if tracked consistently.
- Final path length.
- Whether a path was found.

Provide a comparison view that can show BFS, DFS, and A* results for the same maze. Use JavaFX `BarChart` and/or `LineChart` where they add value, for example comparing explored cells and execution time. Label axes and units clearly. Do not compare timings from runs on different maze instances as though they were equivalent.

### 8.6 Legend and educational explanation

Include a persistent or easily accessible legend for wall, open cell, start, goal, frontier, explored cell, and final path. Include brief descriptions of BFS, DFS, and A* that explain their core difference without overwhelming the workspace.

## 9. Suggested Project Structure

Use a clean package structure similar to the following. Adapt names if the existing repository already has an established convention.

```text
MazeLab/
├── pom.xml
├── README.md
├── DESIGN.md
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/mazelab/
    │   │       ├── Main.java
    │   │       ├── model/
    │   │       │   ├── Cell.java
    │   │       │   ├── Maze.java
    │   │       │   └── Position.java
    │   │       ├── generator/
    │   │       │   └── MazeGenerator.java
    │   │       ├── solver/
    │   │       │   ├── Solver.java
    │   │       │   ├── BFS.java
    │   │       │   ├── DFS.java
    │   │       │   └── AStar.java
    │   │       ├── events/
    │   │       │   ├── SearchEvent.java
    │   │       │   └── SearchEventType.java
    │   │       ├── result/
    │   │       │   └── SearchResult.java
    │   │       ├── service/
    │   │       │   └── SimulationService.java
    │   │       ├── visualization/
    │   │       │   ├── MazeCanvasRenderer.java
    │   │       │   └── AnimationController.java
    │   │       └── controller/
    │   │           └── MainController.java
    │   └── resources/
    │       ├── fxml/
    │       │   └── main-view.fxml
    │       ├── css/
    │       │   └── mazelab.css
    │       └── images/
    └── test/
        └── java/
            └── com/mazelab/
                ├── generator/
                └── solver/
```

Keep model, generator, solver, event, result, and benchmark logic free of JavaFX imports. JavaFX-specific classes should live in the UI/visualization/controller layer.

## 10. Testing Requirements

Use JUnit 5. Focus first on testing the engine independently from the UI.

At minimum, test:

### Maze generation

- The same dimensions and seed generate the same maze.
- Different seeds can produce different layouts (write this test so it is not based on a fragile assumption that every pair of seeds must differ).
- All intended logical maze cells are connected.
- Start and goal are valid open cells.
- Invalid dimensions are rejected cleanly.
- Large mazes generate without recursive stack use.

### Search algorithms

- BFS finds a path when one exists.
- DFS finds a valid path when one exists.
- A* finds a path when one exists.
- BFS and A* path lengths match on unit-cost four-direction mazes.
- DFS's returned path is valid; do not assert it is always longer than BFS.
- Every adjacent pair in a returned path is a legal move through open cells.
- Parent reconstruction produces a path beginning at start and ending at goal.
- Unreachable-goal cases are handled correctly if arbitrary mazes are supported.
- Event sequences contain valid cells and preserve the required event ordering.
- Search results and metrics are internally consistent.

### UI/playback checks

Where practical, test event playback state transitions and controls separately from rendering. Do not make engine tests depend on JavaFX startup.

## 11. Performance, Reliability, and Code Quality

- Avoid recursion in maze generation.
- Avoid creating one JavaFX `Node` per maze cell; use Canvas rendering.
- Avoid doing long-running calculations on the JavaFX Application Thread.
- Use immutable or safely shared result data when passing results from background work to the UI.
- Prevent stale background results from overwriting a newer maze or run.
- Handle cancellation and exceptions gracefully.
- Keep algorithms readable and explain non-obvious logic with concise comments.
- Use meaningful names, small focused classes, and clear responsibilities.
- Avoid unnecessary abstractions, global mutable state, duplicated algorithm code, and hard-coded UI dimensions.
- Make random seeds and benchmark settings visible so results can be reproduced.
- Use `System.nanoTime()` or another monotonic time source for measuring elapsed algorithm time.
- Clearly distinguish algorithm execution time from animation duration and UI rendering time.

## 12. User Experience and Application States

Design and implement clear behavior for these states:

1. **Initial:** show a valid default maze or a clear initial generation action.
2. **Generating:** indicate that generation is in progress and prevent conflicting actions.
3. **Ready:** maze is displayed; no current result is being played.
4. **Solving:** show progress or a busy state without freezing the interface.
5. **Solved / Ready to play:** results and metrics are available; playback can begin.
6. **Playing:** events are being animated; controls reflect the current state.
7. **Paused:** playback is stopped at the current event.
8. **Completed:** the final path is visible and metrics remain available.
9. **No path / Error:** explain what happened and provide a sensible recovery action.

Avoid confusing combinations such as allowing maze regeneration while an old animation continues. Cancel or invalidate prior work safely when settings change.

## 13. README and Developer Documentation

Create or update `README.md` with:

- What MazeLab does.
- Main features and algorithms.
- Requirements (JDK version and Maven).
- How to run the project with Maven.
- How to run tests.
- A brief explanation of the package structure.
- How seed-based reproducibility works.
- How algorithm metrics are measured.

Document any limitations or design decisions that matter for interpreting the comparison results.

## 14. Implementation Workflow

Implement the project in small, verifiable stages:

### Stage 1 — Inspect and scaffold

- Inspect the repository and the supplied `DESIGN.md`.
- Confirm Java and Maven setup.
- Create or update `pom.xml` with JavaFX, the JavaFX Maven plugin, and JUnit 5.
- Create the package structure and a minimal application entry point.
- Confirm the project launches.

### Stage 2 — Build the engine

- Implement the maze model and deterministic iterative generator.
- Implement the shared solver interface and result model.
- Implement BFS, DFS, and A*.
- Add ordered search events and timing/metrics.
- Add JUnit tests for generation and algorithms.
- Run all tests and fix failures before proceeding.

### Stage 3 — Build the JavaFX interface

- Create the main FXML layout and controller.
- Add the JavaFX CSS theme based on `DESIGN.md`.
- Implement Canvas rendering and the color legend.
- Add maze configuration and generation controls.
- Verify resizing and larger grid rendering.

### Stage 4 — Add event playback

- Connect solver results to the playback controller.
- Add Play, Pause, Step, Reset, and speed controls.
- Ensure playback uses recorded events and does not rerun the solver unnecessarily.
- Verify that the final path appears at the correct point in the animation.

### Stage 5 — Add comparison and polish

- Add metrics and algorithm comparison.
- Add charts where useful.
- Improve empty, busy, error, and completion states.
- Check visual consistency, spacing, contrast, and accessibility.
- Run the full test suite and verify a clean Maven launch.

Do not skip engine tests in order to make the UI look complete. A visually polished application with incorrect pathfinding is not an acceptable result.

## 15. Definition of Done

MazeLab is considered complete when:

- The project builds and launches with Maven on a supported JDK.
- A seeded maze can be generated reproducibly using an iterative algorithm.
- BFS, DFS, and A* all solve the same maze using the same movement rules.
- BFS and A* return shortest paths; DFS returns a valid path but is not described as optimal.
- Solver results include paths, exploration order, ordered events, and execution metrics.
- The JavaFX Canvas displays the maze and distinct simulation states clearly.
- Users can configure a maze, select an algorithm, run it, and control playback.
- The event animation can be paused, stepped, reset, and replayed.
- Results can be compared fairly on the same maze.
- JUnit 5 tests cover the essential maze-generation and pathfinding behavior.
- The UI follows the adapted visual direction in `DESIGN.md` without copying unrelated content from the reference.
- The README explains setup, execution, testing, and key design decisions.

## 16. Final Instructions to the Coding Assistant

Start by inspecting the existing files and `DESIGN.md`. Then provide a concise implementation plan and proceed to implement the application. Do not merely return another specification.

Make reasonable decisions without repeatedly asking the user to approve routine engineering choices. If a critical issue blocks implementation, explain the exact blocker and provide the best partial implementation possible.

After each stage:

1. Summarize what was implemented.
2. List the important files created or changed.
3. Run the relevant Maven build or tests.
4. Report the actual result, including failures; never claim a build or test passed unless it was run successfully.
5. State the next concrete implementation step.

Prioritize correctness, maintainability, and a clear educational visualization over unnecessary complexity.
