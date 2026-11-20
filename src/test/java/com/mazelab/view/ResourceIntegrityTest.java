package com.mazelab.view;

import com.mazelab.Main;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("UI Resource & FXML/CSS Integrity Tests")
class ResourceIntegrityTest {

    @Test
    @DisplayName("main-view.fxml exists on classpath and is well-formed XML")
    void mainViewFxmlWellFormed() throws Exception {
        URL fxmlUrl = getClass().getResource("/com/mazelab/view/main-view.fxml");
        assertNotNull(fxmlUrl, "Resource /com/mazelab/view/main-view.fxml must be present on classpath");

        try (InputStream in = fxmlUrl.openStream()) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            var doc = builder.parse(in);
            assertNotNull(doc, "Parsed XML document must not be null");
            assertEquals("BorderPane", doc.getDocumentElement().getLocalName());
        }
    }

    @Test
    @DisplayName("mazelab.css exists and contains all required DESIGN.md color tokens")
    void mazelabCssContainsDesignTokens() throws Exception {
        URL cssUrl = getClass().getResource("/com/mazelab/css/mazelab.css");
        assertNotNull(cssUrl, "Resource /com/mazelab/css/mazelab.css must be present on classpath");

        String cssContent;
        try (InputStream in = cssUrl.openStream()) {
            cssContent = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertFalse(cssContent.isBlank(), "mazelab.css must not be empty");

        // Verify DESIGN.md color tokens
        assertTrue(cssContent.contains("#04070a"), "Abyss (#04070a) missing in CSS");
        assertTrue(cssContent.contains("#0f1214"), "Obsidian (#0f1214) missing in CSS");
        assertTrue(cssContent.contains("#090c0f"), "Carbon (#090c0f) missing in CSS");
        assertTrue(cssContent.contains("#1a1d1f"), "Charcoal (#1a1d1f) missing in CSS");
        assertTrue(cssContent.contains("#ff6314"), "Signal Orange (#ff6314) missing in CSS");
        assertTrue(cssContent.contains("#33ffac"), "Node Green (#33ffac) missing in CSS");
        assertTrue(cssContent.contains("#16c4ff"), "Node Cyan (#16c4ff) missing in CSS");
        assertTrue(cssContent.contains("#ff2ad4"), "Node Magenta (#ff2ad4) missing in CSS");
        assertTrue(cssContent.contains("#5b76ff"), "Node Violet (#5b76ff) missing in CSS");

        // Verify button and card geometries
        assertTrue(cssContent.contains("24"), "Pill radius (24) missing in CSS");
        assertTrue(cssContent.contains("8"), "Card radius (8) missing in CSS");
    }

    @Test
    @DisplayName("Main class configuration matches specification requirements")
    void mainConfigurationConstants() {
        assertEquals("MazeLab // Algorithmic Search Command Center", Main.APP_TITLE);
        assertEquals(1024.0, Main.MIN_STAGE_WIDTH);
        assertEquals(768.0, Main.MIN_STAGE_HEIGHT);
    }
}
