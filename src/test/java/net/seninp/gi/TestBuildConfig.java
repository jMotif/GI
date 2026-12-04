package net.seninp.gi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Checks on the build configuration that a code test cannot see.
 */
public class TestBuildConfig {

  private static final Pattern MVN_INSTALL = Pattern.compile("\\bmvn\\b.*\\binstall\\b");

  /**
   * No CI job may install a dependency from source: an install under a released version
   * shadows the jar from Maven Central and can reach the shared Maven cache (GI-7).
   */
  @Test
  public void testWorkflowsDoNotInstallFromSource() throws IOException {
    try (DirectoryStream<Path> workflows = Files.newDirectoryStream(Paths.get(".github/workflows"),
        "*.yml")) {
      for (Path wf : workflows) {
        for (String line : Files.readAllLines(wf, StandardCharsets.UTF_8)) {
          assertFalse(wf + ": " + line.trim(), MVN_INSTALL.matcher(line).find());
        }
      }
    }
  }

  /**
   * The library must not pass a Logback binding on to its consumers (GI-19).
   */
  @Test
  public void testLogbackIsNotTransitive() throws Exception {
    Document pom = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new File("pom.xml"));
    NodeList deps = pom.getElementsByTagName("dependency");
    int found = 0;
    for (int i = 0; i < deps.getLength(); i++) {
      Element dep = (Element) deps.item(i);
      if ("logback-classic".equals(text(dep, "artifactId"))) {
        found++;
        boolean notTransitive = "test".equals(text(dep, "scope"))
            || "true".equals(text(dep, "optional"));
        assertTrue("logback-classic must be test-scoped or optional", notTransitive);
      }
    }
    assertEquals(1, found);
  }

  /**
   * The jar ships no SimpleLogger configuration; there is no SimpleLogger binding (GI-19). The
   * check reads this project's resources: jmotif-sax 2.0.3 puts its own copy on the classpath.
   */
  @Test
  public void testNoSimpleLoggerConfig() {
    assertFalse(Files.exists(Paths.get("src/main/resources/simplelogger.properties")));
  }

  private static String text(Element parent, String tag) {
    NodeList nodes = parent.getElementsByTagName(tag);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
  }

}
