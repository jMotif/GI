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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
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

  private static final Pattern RUN_KEY = Pattern.compile("^(\\s*(?:-\\s+)?)run:(.*)$");

  /**
   * No CI job may install a dependency from source: an install under a released version
   * shadows the jar from Maven Central and can reach the shared Maven cache (GI-7).
   */
  @Test
  public void testWorkflowsDoNotInstallFromSource() throws IOException {
    try (DirectoryStream<Path> workflows = Files.newDirectoryStream(Paths.get(".github/workflows"),
        "*.yml")) {
      for (Path wf : workflows) {
        for (String command : runCommands(Files.readAllLines(wf, StandardCharsets.UTF_8))) {
          assertFalse(wf + ": " + command, MVN_INSTALL.matcher(command).find());
        }
      }
    }
  }

  /**
   * Returns each run: step as one line, so that a command folded over several lines
   * (run: >- or run: |) is matched as a whole.
   */
  static List<String> runCommands(List<String> lines) {
    List<String> commands = new ArrayList<String>();
    for (int i = 0; i < lines.size(); i++) {
      Matcher m = RUN_KEY.matcher(lines.get(i));
      if (!m.matches()) {
        continue;
      }
      int keyIndent = m.group(1).length();
      StringBuilder sb = new StringBuilder(m.group(2).trim());
      // block lines are those indented deeper than the run: key
      while (i + 1 < lines.size() && (lines.get(i + 1).isBlank()
          || indent(lines.get(i + 1)) > keyIndent)) {
        i++;
        sb.append(' ').append(lines.get(i).trim());
      }
      commands.add(sb.toString().trim());
    }
    return commands;
  }

  private static int indent(String line) {
    int n = 0;
    while (n < line.length() && line.charAt(n) == ' ') {
      n++;
    }
    return n;
  }

  /**
   * The block reader joins folded and literal run: steps; the check would miss an install
   * written on its own line otherwise.
   */
  @Test
  public void testRunCommandsJoinsBlocks() {
    List<String> steps = runCommands(Arrays.asList("    - name: a",
        "      run: >-", "        mvn -B -P single -DskipTests -f ../SAX/pom.xml",
        "        install", "    - name: b", "      run: mvn -B package",
        "    - run: |", "        echo one", "", "        echo two", "      env:", "        X: y"));
    assertEquals(Arrays.asList(">- mvn -B -P single -DskipTests -f ../SAX/pom.xml install",
        "mvn -B package", "| echo one  echo two"), steps);
    assertTrue(MVN_INSTALL.matcher(steps.get(0)).find());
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
