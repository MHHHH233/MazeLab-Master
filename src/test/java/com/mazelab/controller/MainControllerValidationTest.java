package com.mazelab.controller;

import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.MazeSolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MainController Validation, Seed Parsing & Solver Factory")
class MainControllerValidationTest {

    @Nested
    @DisplayName("Dimension Validation (Odd numbers: 5 to 201)")
    class DimensionValidationTests {

        @ParameterizedTest
        @CsvSource({
                "15, 15",
                "31, 31",
                "51, 51",
                "101, 101",
                "5, 5",
                "201, 201",
                "15, 51",
                "61, 19"
        })
        @DisplayName("Valid odd dimensions between 5 and 201 pass validation")
        void validOddDimensionsPass(String rows, String cols) {
            MainController.ValidationResult result = MainController.validateDimensions(rows, cols);
            assertTrue(result.valid(), "Expected dimensions " + rows + "x" + cols + " to be valid");
            assertNull(result.errorMessage());
            assertEquals(Integer.parseInt(rows), result.rows());
            assertEquals(Integer.parseInt(cols), result.cols());
        }

        @ParameterizedTest
        @CsvSource({
                "30, 30",
                "15, 16",
                "16, 15",
                "50, 50"
        })
        @DisplayName("Even dimensions are rejected with informative message")
        void evenDimensionsRejected(String rows, String cols) {
            MainController.ValidationResult result = MainController.validateDimensions(rows, cols);
            assertFalse(result.valid());
            assertNotNull(result.errorMessage());
            assertTrue(result.errorMessage().toLowerCase().contains("odd"));
        }

        @ParameterizedTest
        @CsvSource({
                "3, 3",
                "1, 1",
                "4, 4",
                "0, 15",
                "-5, 15"
        })
        @DisplayName("Dimensions below minimum (5) are rejected")
        void belowMinimumRejected(String rows, String cols) {
            MainController.ValidationResult result = MainController.validateDimensions(rows, cols);
            assertFalse(result.valid());
            assertNotNull(result.errorMessage());
            assertTrue(result.errorMessage().contains("at least"));
        }

        @ParameterizedTest
        @CsvSource({
                "203, 201",
                "201, 205",
                "301, 301",
                "501, 501"
        })
        @DisplayName("Dimensions above maximum (201) are rejected")
        void aboveMaximumRejected(String rows, String cols) {
            MainController.ValidationResult result = MainController.validateDimensions(rows, cols);
            assertFalse(result.valid());
            assertNotNull(result.errorMessage());
            assertTrue(result.errorMessage().contains("cannot exceed"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "xyz", "31.5", "ten", "12a"})
        @DisplayName("Non-integer inputs are rejected cleanly without crashing")
        void nonIntegerInputsRejected(String badInput) {
            MainController.ValidationResult result1 = MainController.validateDimensions(badInput, "31");
            assertFalse(result1.valid());
            assertTrue(result1.errorMessage().contains("valid integers"));

            MainController.ValidationResult result2 = MainController.validateDimensions("31", badInput);
            assertFalse(result2.valid());
            assertTrue(result2.errorMessage().contains("valid integers"));
        }

        @Test
        @DisplayName("Null or empty dimension inputs are rejected")
        void nullOrEmptyInputsRejected() {
            assertFalse(MainController.validateDimensions(null, "31").valid());
            assertFalse(MainController.validateDimensions("31", null).valid());
            assertFalse(MainController.validateDimensions("", "").valid());
            assertFalse(MainController.validateDimensions("   ", "   ").valid());
        }

        @Test
        @DisplayName("Surrounding whitespace on valid dimensions is trimmed safely")
        void whitespaceTrimmedSuccessfully() {
            MainController.ValidationResult result = MainController.validateDimensions("  31  ", "  31  ");
            assertTrue(result.valid());
            assertEquals(31, result.rows());
            assertEquals(31, result.cols());
        }
    }

    @Nested
    @DisplayName("Seed Parsing & Text Hashing")
    class SeedParsingTests {

        @Test
        @DisplayName("Numeric seed string is parsed directly")
        void numericSeedParsedDirectly() {
            assertEquals(42L, MainController.parseSeed("42"));
            assertEquals(123456789L, MainController.parseSeed("123456789"));
            assertEquals(-9999L, MainController.parseSeed("-9999"));
            assertEquals(0L, MainController.parseSeed("0"));
        }

        @Test
        @DisplayName("Numeric seed with surrounding whitespace is parsed properly")
        void numericSeedWithWhitespace() {
            assertEquals(100L, MainController.parseSeed("   100   "));
        }

        @Test
        @DisplayName("Null or blank seed returns default seed fallback")
        void nullOrBlankReturnsDefault() {
            assertEquals(MainController.DEFAULT_SEED, MainController.parseSeed(null));
            assertEquals(MainController.DEFAULT_SEED, MainController.parseSeed(""));
            assertEquals(MainController.DEFAULT_SEED, MainController.parseSeed("   "));
        }

        @Test
        @DisplayName("Arbitrary alphanumeric text is hashed deterministically to 64-bit long")
        void textSeedHashedDeterministically() {
            long hash1 = MainController.parseSeed("mazelab-alpha");
            long hash2 = MainController.parseSeed("mazelab-alpha");
            assertEquals(hash1, hash2, "Identical string must produce bit-identical hash");

            long hashBeta = MainController.parseSeed("mazelab-beta");
            assertNotEquals(hash1, hashBeta, "Distinct strings should produce distinct hashes");
        }

        @Test
        @DisplayName("Consistent hash values across independent runs")
        void deterministicCrossVerification() {
            long hash = MainController.parseSeed("seed_test_123");
            long repeat = MainController.parseSeed("seed_test_123");
            assertEquals(hash, repeat);
        }
    }

    @Nested
    @DisplayName("Solver Factory Integration")
    class SolverFactoryTests {

        @Test
        @DisplayName("createSolver constructs corresponding solver instances")
        void createsMatchingSolvers() {
            MazeSolver bfsSolver = MainController.createSolver(AlgorithmType.BFS);
            assertInstanceOf(BreadthFirstSearch.class, bfsSolver);
            assertEquals(AlgorithmType.BFS, bfsSolver.getAlgorithmType());

            MazeSolver dfsSolver = MainController.createSolver(AlgorithmType.DFS);
            assertInstanceOf(DepthFirstSearch.class, dfsSolver);
            assertEquals(AlgorithmType.DFS, dfsSolver.getAlgorithmType());

            MazeSolver astarSolver = MainController.createSolver(AlgorithmType.ASTAR);
            assertInstanceOf(AStarSearch.class, astarSolver);
            assertEquals(AlgorithmType.ASTAR, astarSolver.getAlgorithmType());
        }
    }
}
