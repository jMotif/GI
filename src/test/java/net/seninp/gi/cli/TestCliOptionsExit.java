package net.seninp.gi.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import net.seninp.gi.rulepruner.RulePrunerPrinter;

/**
 * Runs each CLI in a child JVM: an unknown option, a bad -b grid or a bad --subsample prints one
 * message line with no stack trace, exits with the code of the CLI's other parsing errors and
 * writes nothing; --help prints the usage and exits 0. Each bad run would succeed without the
 * bad argument, as it did before for the unknown option and --subsample 2.
 */
public class TestCliOptionsExit {

  private static final String DATA = "src/resources/test-data/ecg0606.txt";
  private static final String GRID = "10 100 30 2 8 3 2 8 3";

  /** The child's exit code, stdout and stderr lines. */
  private static final class Result {
    final int exitCode;
    final List<String> stdout;
    final List<String> stderr;

    Result(int exitCode, List<String> stdout, List<String> stderr) {
      this.exitCode = exitCode;
      this.stdout = stdout;
      this.stderr = stderr;
    }
  }

  private static Result run(Class<?> mainClass, String... args)
      throws IOException, InterruptedException {
    String java = System.getProperty("java.home") + File.separator + "bin" + File.separator
        + "java";
    List<String> cmd = new ArrayList<>(Arrays.asList(java, "-cp",
        System.getProperty("java.class.path"), mainClass.getName()));
    cmd.addAll(Arrays.asList(args));
    File out = File.createTempFile("cli-options", ".out");
    File err = File.createTempFile("cli-options", ".err");
    try {
      ProcessBuilder pb = new ProcessBuilder(cmd).redirectError(err).redirectOutput(out);
      // the JVM prints "Picked up ..." on stderr when either is set, and stderr is compared exactly
      pb.environment().remove("JAVA_TOOL_OPTIONS");
      pb.environment().remove("JDK_JAVA_OPTIONS");
      Process p = pb.start();
      try {
        assertTrue(mainClass.getSimpleName() + " did not exit", p.waitFor(60, TimeUnit.SECONDS));
      }
      finally {
        // the child outlives the test when waitFor times out or the test's own timeout
        // interrupts it
        if (p.isAlive()) {
          p.destroyForcibly();
        }
      }
      return new Result(p.exitValue(), Files.readAllLines(out.toPath(), StandardCharsets.UTF_8),
          Files.readAllLines(err.toPath(), StandardCharsets.UTF_8));
    }
    finally {
      Files.deleteIfExists(out.toPath());
      Files.deleteIfExists(err.toPath());
    }
  }

  private static void assertMessageOnly(Result r, String message) {
    assertEquals(String.join("\n", r.stderr), Arrays.asList(message), r.stderr);
  }

  @Test(timeout = 120000)
  public void ts2GrammarRejectsAnUnknownOptionAndExits1() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    Result r = run(TS2Grammar.class, "-d", DATA, "-o", output.getPath(), "--bogus", "5");
    assertMessageOnly(r, "unknown option: --bogus");
    assertEquals(1, r.exitCode);
    assertFalse("wrote output", output.exists());
  }

  @Test(timeout = 120000)
  public void rulePrunerPrinterRejectsBadArgumentsAndExits255() throws Exception {
    String[][] cases = { { "--bogus", "5", "unknown option: --bogus" },
        { "stray", null, "unexpected argument: stray" },
        { "-b", "10 20", "the grid boundaries must contain exactly 9 whitespace-separated"
            + " integers, got 2: \"10 20\"" },
        { "--subsample", "2", "--subsample must be a fraction in (0, 1], got 2.0" },
        // before, an empty grid wrote the header and ended in an IndexOutOfBoundsException
        { "-b", "100 100 10 4 5 1 4 5 1", "the window minimum 100 equals its maximum, which is"
            + " exclusive, so the grid is empty: \"100 100 10 4 5 1 4 5 1\"" },
        { "-b", "10 100 30 0 8 3 2 8 3",
            "the PAA minimum must be at least 1, got 0: \"10 100 30 0 8 3 2 8 3\"" } };
    for (String[] c : cases) {
      Path dir = Files.createTempDirectory("cli-options");
      File output = dir.resolve("out.txt").toFile();
      List<String> args = new ArrayList<>(Arrays.asList("-d", DATA, "-o", output.getPath()));
      if (!"-b".equals(c[0])) {
        args.addAll(Arrays.asList("-b", GRID));
      }
      args.add(c[0]);
      if (c[1] != null) {
        args.add(c[1]);
      }
      Result r = run(RulePrunerPrinter.class, args.toArray(new String[0]));
      assertMessageOnly(r, c[2]);
      // System.exit(-1): 255 on Linux and macOS, -1 on Windows
      assertEquals(c[0], 255, r.exitCode & 0xFF);
      assertFalse(c[0] + " wrote output", output.exists());
    }
  }

  /**
   * A fraction that keeps no point of the series is checked once the data is read, before any
   * work. The parameter summary comes first on stderr, as in every run; before, the run ended in a
   * SAXException stack trace.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterRejectsASubsampleOfNoPointsAndExits255() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    Result r = run(RulePrunerPrinter.class, "-d", DATA, "-o", output.getPath(), "-b", GRID,
        "--subsample", "1e-9");
    String stderr = String.join("\n", r.stderr);
    assertEquals(stderr, "--subsample 1.0E-9 keeps 0 of the 2299 points",
        r.stderr.get(r.stderr.size() - 1));
    assertFalse(stderr, stderr.contains("Exception"));
    assertEquals(255, r.exitCode & 0xFF);
    assertFalse("wrote output", output.exists());
  }

  /**
   * A fraction that keeps one point passes the subsample check: 2.2e-4 of 2,299 points rounds to
   * 1. The run then fails, because every window of the grid is longer than one point; the test
   * checks only that the subsample check let it through.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterKeepsASubsampleOfOnePoint() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    Result r = run(RulePrunerPrinter.class, "-d", DATA, "-o", output.getPath(), "-b", GRID,
        "--subsample", "2.2e-4");
    String stderr = String.join("\n", r.stderr);
    assertTrue(stderr, r.stderr.contains("  working with series of 1 points ... "));
    assertFalse(stderr, stderr.contains("keeps"));
  }

  @Test(timeout = 120000)
  public void helpPrintsTheUsageAndExits0() throws Exception {
    for (Class<?> main : new Class<?>[] { TS2Grammar.class, RulePrunerPrinter.class }) {
      for (String help : new String[] { "--help", "-h" }) {
        Result r = run(main, help);
        String what = main.getSimpleName() + " " + help;
        assertEquals(what + ": " + String.join("\n", r.stderr), 0, r.exitCode);
        assertEquals(what, "Usage: <main class> [options]", r.stdout.get(0));
        assertTrue(what, r.stdout.contains("    --help, -h"));
        assertEquals(what, Arrays.asList(), r.stderr);
      }
    }
  }

}
