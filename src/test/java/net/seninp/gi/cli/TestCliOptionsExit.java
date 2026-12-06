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
 * Runs each CLI in a child JVM: an unknown option, a missing -d or -o, a bad -b grid or a bad
 * --subsample prints one {@code Error:} line with no stack trace, exits with the code of the CLI's other
 * parsing errors and writes nothing; --help prints the usage and exits 0. Each bad run would
 * succeed without the bad argument, as it did before for the unknown option and --subsample 2.
 * RulePrunerPrinter's grid maxima are inclusive, and an argument that starts with @ is a file
 * name, not a file of arguments.
 */
public class TestCliOptionsExit {

  private static final String DATA = "src/resources/test-data/ecg0606.txt";
  private static final String GRID = "10 100 30 2 8 3 2 8 3";

  /** The child's exit code, stdout and stderr lines. */
  static final class Result {
    final int exitCode;
    final List<String> stdout;
    final List<String> stderr;

    Result(int exitCode, List<String> stdout, List<String> stderr) {
      this.exitCode = exitCode;
      this.stdout = stdout;
      this.stderr = stderr;
    }
  }

  static Result run(Class<?> mainClass, String... args)
      throws IOException, InterruptedException {
    return runIn(null, mainClass, args);
  }

  /** Runs the CLI with the working directory dir, or the test's if dir is null. */
  static Result runIn(File dir, Class<?> mainClass, String... args)
      throws IOException, InterruptedException {
    String java = System.getProperty("java.home") + File.separator + "bin" + File.separator
        + "java";
    List<String> cmd = new ArrayList<>(Arrays.asList(java, "-cp",
        System.getProperty("java.class.path"), mainClass.getName()));
    cmd.addAll(Arrays.asList(args));
    File out = File.createTempFile("cli-options", ".out");
    File err = File.createTempFile("cli-options", ".err");
    try {
      ProcessBuilder pb = new ProcessBuilder(cmd).redirectError(err).redirectOutput(out)
          .directory(dir);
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
    assertMessageOnly(r, "Error: unknown option: --bogus");
    assertEquals(1, r.exitCode);
    assertFalse("wrote output", output.exists());
  }

  /**
   * An argument error starts with Error:, as the errors found after parsing do (ruling 76). Before,
   * TS2Grammar printed "the window size must be at least 2, got 1" alone.
   */
  @Test(timeout = 120000)
  public void ts2GrammarArgumentErrorStartsWithError() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    Result r = run(TS2Grammar.class, "-d", DATA, "-o", output.getPath(), "-w", "1");
    assertMessageOnly(r, "Error: the window size must be at least 2, got 1");
    assertEquals(1, r.exitCode);
    assertFalse("wrote output", output.exists());
  }

  /**
   * An argument error starts with Error:, as the errors found after parsing do (ruling 76). Before,
   * RulePrunerPrinter printed "unknown option: --bogus" alone.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterArgumentErrorStartsWithError() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    Result r = run(RulePrunerPrinter.class, "-d", DATA, "-o", output.getPath(), "-b", GRID,
        "--bogus");
    assertMessageOnly(r, "Error: unknown option: --bogus");
    assertEquals(255, r.exitCode & 0xFF);
    assertFalse("wrote output", output.exists());
  }

  @Test(timeout = 120000)
  public void rulePrunerPrinterRejectsBadArgumentsAndExits255() throws Exception {
    String[][] cases = { { "--bogus", "5", "unknown option: --bogus" },
        { "stray", null, "unexpected argument: stray" },
        { "-b", "10 20", "the grid boundaries must contain exactly 9 whitespace-separated"
            + " integers, got 2: \"10 20\"" },
        { "--subsample", "2", "--subsample must be a fraction in (0, 1], got 2.0" },
        // before, a grid whose every PAA size exceeds every window size wrote the header and
        // ended in an IndexOutOfBoundsException
        { "-b", "10 20 10 30 40 10 2 5 1", "the PAA minimum 30 exceeds the largest window size"
            + " 20, so the grid samples no point: \"10 20 10 30 40 10 2 5 1\"" },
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
      // an argument error starts with Error: too (ruling 76)
      assertMessageOnly(r, "Error: " + c[2]);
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
    assertEquals(stderr, "Error: --subsample 1.0E-9 keeps 0 of the 2299 points",
        r.stderr.get(r.stderr.size() - 1));
    assertFalse(stderr, stderr.contains("Exception"));
    assertEquals(255, r.exitCode & 0xFF);
    assertFalse("wrote output", output.exists());
  }

  /**
   * A grid window longer than the series, or than the part --subsample keeps, is checked once the
   * data is read, before any work, with GrammarViz's message. Before, the run wrote the header and
   * ended in a SAXException stack trace. 2.2e-4 of 2,299 points keeps 1 point.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterRejectsGridWindowsLongerThanTheSampleAndExits255()
      throws Exception {
    String[][] cases = {
        { "2000 2400 100 4 5 1 3 4 1", null,
            "the grid visits window sizes up to 2400, which exceeds the series length 2299" },
        { GRID, "2.2e-4", "the grid visits window sizes up to 100, which exceeds the 1 point"
            + " --subsample 2.2E-4 keeps of 2299" },
        { "500 600 100 4 5 1 3 4 1", "0.25", "the grid visits window sizes up to 600, which"
            + " exceeds the 575 points --subsample 0.25 keeps of 2299" } };
    for (String[] c : cases) {
      Path dir = Files.createTempDirectory("cli-options");
      File output = dir.resolve("out.txt").toFile();
      List<String> args = new ArrayList<>(
          Arrays.asList("-d", DATA, "-o", output.getPath(), "-b", c[0]));
      if (c[1] != null) {
        args.addAll(Arrays.asList("--subsample", c[1]));
      }
      Result r = run(RulePrunerPrinter.class, args.toArray(new String[0]));
      String stderr = String.join("\n", r.stderr);
      // an error found after reading the data starts with Error: (ruling 75)
      assertEquals(stderr, "Error: " + c[2], r.stderr.get(r.stderr.size() - 1));
      assertFalse(stderr, stderr.contains("Exception"));
      assertEquals(c[0], 255, r.exitCode & 0xFF);
      assertFalse(c[0] + " wrote output", output.exists());
    }
  }

  /**
   * An empty data file is rejected once it is read. Before, the run wrote the header and ended in
   * a SAXException stack trace.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterRejectsAnEmptySeriesAndExits255() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File data = dir.resolve("empty.txt").toFile();
    Files.write(data.toPath(), new byte[0]);
    File output = dir.resolve("out.txt").toFile();
    Result r = run(RulePrunerPrinter.class, "-d", data.getPath(), "-o", output.getPath(), "-b",
        "2 3 1 1 2 1 2 3 1");
    String stderr = String.join("\n", r.stderr);
    assertEquals(stderr, "Error: the series is empty", r.stderr.get(r.stderr.size() - 1));
    assertFalse(stderr, stderr.contains("Exception"));
    assertEquals(255, r.exitCode & 0xFF);
    assertFalse("wrote output", output.exists());
  }

  /** The window, PAA and alphabet sizes of each output row, as "w,p,a". */
  static List<String> sampledPoints(File output) throws IOException {
    List<String> lines = Files.readAllLines(output.toPath(), StandardCharsets.UTF_8);
    List<String> res = new ArrayList<>();
    for (String line : lines.subList(1, lines.size())) {
      String[] f = line.split(",");
      res.add(f[0] + "," + f[1] + "," + f[2]);
    }
    return res;
  }

  /**
   * The grid maxima are inclusive. Before, "10 20 10 2 4 2 3 4 1" sampled window 10, PAA 2 and
   * alphabet 3 only. In the next three grids a step past the maximum would overflow an int loop
   * variable, on the PAA, window and alphabet axes.
   */
  @Test(timeout = 120000)
  public void rulePrunerPrinterVisitsTheGridMaxima() throws Exception {
    String[][] cases = {
        { "10 20 10 2 4 2 3 4 1", "10,2,3 10,2,4 10,4,3 10,4,4 20,2,3 20,2,4 20,4,3 20,4,4" },
        { "10 20 10 1 2147483647 2147483646 2 3 1", "10,1,2 10,1,3 20,1,2 20,1,3" },
        // a window or alphabet step past Integer.MAX_VALUE: before, the int counter wrapped,
        // sampling windows 10, 8, 6, 4 and 2, or a negative alphabet size
        { "10 2147483647 2147483647 2 4 2 3 4 1", "10,2,3 10,2,4 10,4,3 10,4,4" },
        { "10 20 10 2 4 2 3 2147483647 2147483647", "10,2,3 10,4,3 20,2,3 20,4,3" },
        // windows 30 and 60; PAA 40 is skipped at window 30
        { "30 60 30 20 40 20 4 4 1", "30,20,4 60,20,4 60,40,4" } };
    for (String[] c : cases) {
      Path dir = Files.createTempDirectory("cli-options");
      File output = dir.resolve("out.txt").toFile();
      Result r = run(RulePrunerPrinter.class, "-d", DATA, "-o", output.getPath(), "-b", c[0]);
      assertEquals(c[0] + ": " + String.join("\n", r.stderr), 0, r.exitCode);
      assertEquals(c[0], Arrays.asList(c[1].split(" ")), sampledPoints(output));
    }
  }

  @Test(timeout = 120000)
  public void missingInputOrOutputIsRejected() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    File output = dir.resolve("out.txt").toFile();
    // before, TS2Grammar read the data, inferred the grammar and ended in a NullPointerException
    Result r = run(TS2Grammar.class, "-d", DATA);
    assertMessageOnly(r, "Error: The following option is required: [--data_out | -o]");
    assertEquals(1, r.exitCode);
    r = run(TS2Grammar.class, "-o", output.getPath());
    assertMessageOnly(r, "Error: The following option is required: [--data_in | -d]");
    assertEquals(1, r.exitCode);
    r = run(RulePrunerPrinter.class, "-o", output.getPath(), "-b", GRID);
    assertMessageOnly(r, "Error: The following option is required: [--data | -d]");
    assertEquals(255, r.exitCode & 0xFF);
    r = run(RulePrunerPrinter.class, "-d", DATA, "-b", GRID);
    assertMessageOnly(r, "Error: The following option is required: [--out | -o]");
    assertEquals(255, r.exitCode & 0xFF);
    assertFalse("wrote output", output.exists());
  }

  /**
   * An argument that starts with @ is taken literally. Before, JCommander read it as a file of
   * arguments: "-d @ecg.txt" looked for the file ecg.txt and failed.
   */
  @Test(timeout = 120000)
  public void anArgumentStartingWithAtIsAFileName() throws Exception {
    Path dir = Files.createTempDirectory("cli-options");
    Files.copy(new File(DATA).toPath(), dir.resolve("@ecg.txt"));
    File grammar = dir.resolve("@grammar.txt").toFile();
    Result r = runIn(dir.toFile(), TS2Grammar.class, "-d", "@ecg.txt", "-o", "@grammar.txt");
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertTrue("no output", grammar.exists());
    File pruned = dir.resolve("@pruned.txt").toFile();
    r = runIn(dir.toFile(), RulePrunerPrinter.class, "-d", "@ecg.txt", "-o", "@pruned.txt", "-b",
        "100 100 10 4 4 1 4 4 1");
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertEquals(Arrays.asList("100,4,4"), sampledPoints(pruned));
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
