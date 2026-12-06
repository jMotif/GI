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
import java.util.Collections;
import java.util.List;
import org.junit.Assume;
import org.junit.Test;
import net.seninp.gi.cli.TestCliOptionsExit.Result;
import net.seninp.gi.rulepruner.RulePrunerPrinter;

/**
 * Runs each CLI in a child JVM (TestCliOptionsExit.run: killed on timeout) on errors found after
 * parsing: a missing input, an output that cannot be written and a series of NaN only print one
 * {@code Error:} line, exit with the CLI's argument-error code (TS2Grammar 1, RulePrunerPrinter
 * 255) and write no output. With no arguments, each CLI prints an Error: line and the usage on
 * stderr and exits with that code. Also checks TS2Grammar's output file against the intervals it lists, and a
 * RulePrunerPrinter grid point whose PAA size equals the window.
 */
public class TestCliRunErrors {

  private static final String DATA = "src/resources/test-data/ecg0606.txt";
  private static final int DATA_LENGTH = 2299;
  private static final String GRID = "10 20 10 2 4 2 3 3 1";

  /** The exit code that System.exit(-1) gives on Linux and macOS; -1 on Windows. */
  private static int code(Result r) {
    return r.exitCode & 0xFF;
  }

  private static Result ts2Grammar(String in, String out, String... more) throws Exception {
    List<String> args = new ArrayList<>(Arrays.asList("-d", in, "-o", out));
    args.addAll(Arrays.asList(more));
    return TestCliOptionsExit.run(TS2Grammar.class, args.toArray(new String[0]));
  }

  private static Result rulePruner(String in, String out, String... more) throws Exception {
    List<String> args = new ArrayList<>(Arrays.asList("-d", in, "-o", out, "-b", GRID));
    args.addAll(Arrays.asList(more));
    return TestCliOptionsExit.run(RulePrunerPrinter.class, args.toArray(new String[0]));
  }

  /** The file and the directory cases: input name, output name, the expected stderr line. */
  private static String[][] fileCases(Path dir) {
    String missing = dir.resolve("nosuch.txt").toString();
    Path noDir = dir.resolve("nodir");
    String noDirOut = noDir.resolve("out.txt").toString();
    String out = dir.resolve("out.txt").toString();
    return new String[][] {
        { missing, out, "Error: cannot read input file " + missing + ": no such file" },
        { dir.toString(), out, "Error: cannot read input file " + dir + ": it is a directory" },
        { DATA, noDirOut,
            "Error: cannot write output file " + noDirOut + ": no such directory " + noDir },
        { DATA, dir.toString(), "Error: cannot write output file " + dir + ": it is a directory" } };
  }

  /**
   * Before, a missing input ended in a SAXException stack trace and an output in a missing
   * directory was reported with a stack trace and exit 0, after the grammar was inferred.
   */
  @Test(timeout = 240000)
  public void ts2GrammarFileErrorsPrintOneLineAndExit1() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    for (String[] c : fileCases(dir)) {
      Result r = ts2Grammar(c[0], c[1]);
      assertEquals(c[2], Arrays.asList(c[2]), r.stderr);
      assertEquals(c[2], 1, r.exitCode);
      // the parameter summary is printed only once the files pass the checks
      assertEquals(c[2], Collections.emptyList(), r.stdout);
    }
    assertEquals(Arrays.asList(), Arrays.asList(dir.toFile().list()));
  }

  /** Before, a missing input or output printed "error occured while parsing parameters". */
  @Test(timeout = 240000)
  public void rulePrunerPrinterFileErrorsPrintOneLineAndExit255() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    for (String[] c : fileCases(dir)) {
      Result r = rulePruner(c[0], c[1]);
      assertEquals(c[2], Arrays.asList(c[2]), r.stderr);
      assertEquals(c[2], 255, code(r));
    }
    assertEquals(Arrays.asList(), Arrays.asList(dir.toFile().list()));
  }

  /** A series of NaN only: before, both CLIs ran on it with jmotif-sax 2.0.3 and exited 0. */
  @Test(timeout = 240000)
  public void allNaNPrintsOneErrorLineAndWritesNothing() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    Path data = dir.resolve("allnan.txt");
    Files.write(data, Collections.nCopies(400, "NaN"), StandardCharsets.UTF_8);
    String message = "Error: unable to impute NaN: all 400 values of the series are NaN";
    // an existing output file is left as it was
    Path out = dir.resolve("out.txt");
    Files.write(out, Arrays.asList("keep"), StandardCharsets.UTF_8);

    Result r = ts2Grammar(data.toString(), out.toString());
    assertEquals(Arrays.asList(message), r.stderr);
    assertEquals(1, r.exitCode);
    assertEquals(Arrays.asList("keep"), Files.readAllLines(out, StandardCharsets.UTF_8));

    r = rulePruner(data.toString(), out.toString());
    String stderr = String.join("\n", r.stderr);
    // the parameter summary comes first on stderr, as in every run
    assertEquals(stderr, "Rule pruner CLI v.1", r.stderr.get(0));
    assertEquals(stderr, message, r.stderr.get(r.stderr.size() - 1));
    assertFalse(stderr, stderr.contains("Exception"));
    assertEquals(255, code(r));
    assertEquals(Arrays.asList("keep"), Files.readAllLines(out, StandardCharsets.UTF_8));
  }

  /** A 400-point sine, with the given lines put in at the given positions. */
  private static Path sine(Path dir, String name, int from, String... lines) throws Exception {
    List<String> values = new ArrayList<>();
    for (int i = 0; i < 400; i++) {
      values.add(Double.toString(Math.sin(i / 5.0)));
    }
    for (int i = 0; i < lines.length; i++) {
      values.set(from + i, lines[i]);
    }
    Path data = dir.resolve(name);
    Files.write(data, values, StandardCharsets.UTF_8);
    return data;
  }

  /**
   * An infinite value fails inside jmotif-sax 2.1.0, after the grid has started: one Error: line,
   * and RulePrunerPrinter writes no file, not even the header. Before #47 the header was written
   * first; with jmotif-sax 2.0.3 the value ran and the CLIs exited 0.
   */
  @Test(timeout = 240000)
  public void anInfiniteValueGivesOneErrorLineAndNoOutput() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    Path data = sine(dir, "inf.txt", 100, "Infinity");
    String message = "Error: series must be finite, got Inf at index 100";
    File out = dir.resolve("out.txt").toFile();

    Result r = ts2Grammar(data.toString(), out.getPath());
    assertEquals(Arrays.asList(message), r.stderr);
    assertEquals(1, r.exitCode);
    assertFalse(out.exists());

    r = rulePruner(data.toString(), out.getPath());
    String stderr = String.join("\n", r.stderr);
    assertEquals(stderr, message, r.stderr.get(r.stderr.size() - 1));
    assertFalse(stderr, stderr.contains("Exception"));
    assertEquals(255, code(r));
    assertFalse(out.exists());
  }

  /** A series that starts with NaN but has valid values runs: only NaN everywhere is an error. */
  @Test(timeout = 240000)
  public void aLeadingNaNRunIsNotAnError() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    Path data = sine(dir, "lead.txt", 0, Collections.nCopies(50, "NaN").toArray(new String[0]));
    File out = dir.resolve("out.txt").toFile();
    Result r = ts2Grammar(data.toString(), out.getPath());
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertTrue(out.exists());
    File pruned = dir.resolve("pruned.txt").toFile();
    r = rulePruner(data.toString(), pruned.getPath());
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertEquals(Arrays.asList("10,2,3", "10,4,3", "20,2,3", "20,4,3"),
        TestCliOptionsExit.sampledPoints(pruned));
  }

  /** An input the user cannot read; skipped where the file stays readable (root, Windows). */
  @Test(timeout = 240000)
  public void anUnreadableInputGivesOneErrorLine() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    Path data = sine(dir, "noread.txt", 0);
    Assume.assumeTrue(data.toFile().setReadable(false) && !Files.isReadable(data));
    try {
      String out = dir.resolve("out.txt").toString();
      String message = "Error: cannot read input file " + data + ": permission denied";
      Result r = ts2Grammar(data.toString(), out);
      assertEquals(Arrays.asList(message), r.stderr);
      assertEquals(1, r.exitCode);
      r = rulePruner(data.toString(), out);
      assertEquals(Arrays.asList(message), r.stderr);
      assertEquals(255, code(r));
      assertFalse(new File(out).exists());
    }
    finally {
      data.toFile().setReadable(true);
    }
  }

  /**
   * An empty series, or one shorter than the window, gets one Error: line, as RulePrunerPrinter's
   * grid checks against the series do (ruling 75). Before, both ended in a SAXException stack
   * trace.
   */
  @Test(timeout = 240000)
  public void ts2GrammarRejectsASeriesShorterThanTheWindow() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    Path empty = dir.resolve("empty.txt");
    Files.write(empty, new byte[0]);
    Path one = dir.resolve("one.txt");
    Files.write(one, Arrays.asList("1.5"), StandardCharsets.UTF_8);
    String out = dir.resolve("out.txt").toString();
    String[][] cases = { { empty.toString(), "30", "Error: the series is empty" },
        { one.toString(), "30", "Error: the window size 30 exceeds the series length 1" },
        { DATA, "2300", "Error: the window size 2300 exceeds the series length 2299" } };
    for (String[] c : cases) {
      Result r = ts2Grammar(c[0], out, "-w", c[1]);
      assertEquals(c[2], Arrays.asList(c[2]), r.stderr);
      assertEquals(c[2], 1, r.exitCode);
      assertFalse(c[2], new File(out).exists());
    }
    // a window as long as the series fits
    Result r = ts2Grammar(DATA, out, "-w", "2299", "-p", "4");
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertTrue(new File(out).exists());
  }

  /**
   * -w, -p and -a are checked while parsing, with the -b grid's bounds. Before, -p 0 wrote a
   * grammar of R0 only and exited 0, and the others ended in a stack trace.
   */
  @Test(timeout = 240000)
  public void ts2GrammarChecksTheSizesWhileParsing() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    String out = dir.resolve("out.txt").toString();
    String[][] cases = { { "-w", "1", "the window size must be at least 2, got 1" },
        { "-p", "0", "the PAA size must be at least 1, got 0" },
        { "-a", "1", "the alphabet size must be in 2..20, the range NormalAlphabet supports,"
            + " got 1" },
        { "-a", "21", "the alphabet size must be in 2..20, the range NormalAlphabet supports,"
            + " got 21" },
        { "-p", "31", "the PAA size 31 exceeds the window size 30" } };
    for (String[] c : cases) {
      Result r = ts2Grammar(DATA, out, c[0], c[1]);
      // an argument error starts with Error: (ruling 76)
      assertEquals(c[2], Arrays.asList("Error: " + c[2]), r.stderr);
      assertEquals(c[2], 1, r.exitCode);
      assertFalse(c[2], new File(out).exists());
    }
    // the bounds themselves are accepted: window 2 with PAA 2, alphabet 20
    Result r = ts2Grammar(DATA, out, "-w", "2", "-p", "2", "-a", "20");
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertTrue(new File(out).exists());
  }

  /**
   * No arguments is a missing required option: one Error: line naming -d and -o, then the usage,
   * on stderr, nothing on stdout, and the argument-error code. Before, TS2Grammar exited 10 and
   * RulePrunerPrinter 0; until ruling 76 the usage came without the Error: line.
   */
  @Test(timeout = 240000)
  public void noArgumentsPrintTheUsageAndExitWithTheArgumentErrorCode() throws Exception {
    Result r = TestCliOptionsExit.run(TS2Grammar.class);
    assertEquals(1, r.exitCode);
    assertEquals(Collections.emptyList(), r.stdout);
    assertMissingBoth(r.stderr.get(0), "[--data_in | -d]", "[--data_out | -o]");
    assertEquals(TestCliOptionsExit.run(TS2Grammar.class, "--help").stdout,
        r.stderr.subList(1, r.stderr.size()));

    r = TestCliOptionsExit.run(RulePrunerPrinter.class);
    assertEquals(255, code(r));
    assertEquals(Collections.emptyList(), r.stdout);
    assertMissingBoth(r.stderr.get(0), "[--data | -d]", "[--out | -o]");
    assertEquals(TestCliOptionsExit.run(RulePrunerPrinter.class, "-h").stdout,
        r.stderr.subList(1, r.stderr.size()));
  }

  /** JCommander names the missing options in no fixed order. */
  private static void assertMissingBoth(String line, String in, String out) {
    String prefix = "Error: The following options are required: ";
    assertTrue(line,
        line.equals(prefix + in + ", " + out) || line.equals(prefix + out + ", " + in));
  }

  /**
   * The output's summary lines agree with the rules it lists: the coverage line and the
   * non-covered intervals with the coverage the listed intervals give, and each minimum with the
   * smallest value among the rules (before, every minimum was 0). The header lines start with #,
   * and the first rule's marker is "/// R0" (before, "#/// R0").
   */
  @Test(timeout = 240000)
  public void ts2GrammarOutputAgreesWithItsRules() throws Exception {
    // the algorithm, its name in the header, the window and PAA sizes; at window 2 and
    // alphabet 20 the rules cover every point, so the coverage minimum is not 0
    String[][] runs = { { "SEQUITUR", "Sequitur", "30", "6" }, { "REPAIR", "RePair", "30", "6" },
        { "SEQUITUR", "Sequitur", "2", "2", "-a", "20" } };
    for (String[] run : runs) {
      String gi = String.join(" ", run);
      int window = Integer.parseInt(run[2]);
      List<String> args = new ArrayList<>(Arrays.asList("-g", run[0], "-w", run[2], "-p", run[3]));
      args.addAll(Arrays.asList(run).subList(4, run.length));
      Path dir = Files.createTempDirectory("cli-errors");
      Path out = dir.resolve("out.txt");
      Result r = ts2Grammar(DATA, out.toString(), args.toArray(new String[0]));
      assertEquals(gi + ": " + String.join("\n", r.stderr), 0, r.exitCode);
      List<String> lines = Files.readAllLines(out, StandardCharsets.UTF_8);

      int r0 = lines.indexOf("/// R0");
      assertTrue(gi, r0 > 0);
      assertEquals(gi, "#GrammarViz2 CLI converter v.1", lines.get(0));
      assertEquals(gi, "#  GI implementation:           " + run[1], lines.get(r0 - 2));
      assertEquals(gi, "#", lines.get(r0 - 1));
      for (String line : lines.subList(0, r0)) {
        assertTrue(gi + ": " + line, line.startsWith("#"));
      }

      // the rules after R0: intervals, use and mean length
      int[] coverage = new int[DATA_LENGTH];
      int rules = 0;
      int minLength = Integer.MAX_VALUE;
      int minUse = Integer.MAX_VALUE;
      int minIntervals = Integer.MAX_VALUE;
      int[] starts = null;
      // R0's own lines come first; the stats leave R0 out
      boolean inR0 = true;
      for (String line : lines.subList(r0 + 1, lines.size())) {
        if (line.startsWith("/// R")) {
          rules++;
          starts = null;
          inR0 = false;
        }
        else if (inR0) {
          continue;
        }
        else if (line.startsWith("subsequence starts: ")) {
          starts = ints(line.substring("subsequence starts: ".length()));
          minIntervals = Math.min(minIntervals, starts.length);
        }
        else if (line.startsWith("subsequence lengths: ")) {
          int[] lengths = ints(line.substring("subsequence lengths: ".length()));
          for (int i = 0; i < lengths.length; i++) {
            for (int j = starts[i]; j < starts[i] + lengths[i]; j++) {
              coverage[j]++;
            }
          }
        }
        else if (line.startsWith("rule use frequency ")) {
          minUse = Math.min(minUse, Integer.parseInt(line.substring(19)));
        }
        else if (line.startsWith("mean length ")) {
          minLength = Math.min(minLength, Integer.parseInt(line.substring(12)));
        }
      }
      assertTrue(gi, rules > 10);
      // every interval spans at least one window
      assertTrue(gi + ": " + minLength, minLength >= window);

      int min = Integer.MAX_VALUE;
      int max = 0;
      int sum = 0;
      int zeros = 0;
      int zeroPoints = 0;
      for (int i = 0; i < DATA_LENGTH; i++) {
        min = Math.min(min, coverage[i]);
        max = Math.max(max, coverage[i]);
        sum += coverage[i];
        if (coverage[i] == 0) {
          zeroPoints++;
          if (i == 0 || coverage[i - 1] > 0) {
            zeros++;
          }
        }
      }
      String cov = min + "\t" + max + "\t" + ((double) sum / (double) DATA_LENGTH);
      assertTrue(gi, lines.contains("# rules: " + rules));
      assertTrue(gi + ": " + cov, lines.contains("# coverage\t" + cov));
      assertTrue(gi, lines.contains(
          "# non-covered intervals " + zeros + ", of total " + zeroPoints + " point(s)"));
      assertTrue(gi, startsWith(lines, "# length\t" + minLength + "\t"));
      assertTrue(gi, startsWith(lines, "# ruleuse\t" + minUse + "\t"));
      assertTrue(gi, startsWith(lines, "# occurrence\t" + minIntervals + "\t"));
      assertTrue(gi, lines.get(lines.size() - 1).endsWith("\t" + cov));
    }
  }

  private static boolean startsWith(List<String> lines, String prefix) {
    for (String line : lines) {
      if (line.startsWith(prefix)) {
        return true;
      }
    }
    return false;
  }

  /** Parses Arrays.toString output, such as "[1, 2]". */
  private static int[] ints(String s) {
    String body = s.substring(1, s.length() - 1).trim();
    if (body.isEmpty()) {
      return new int[0];
    }
    return Arrays.stream(body.split(", ")).mapToInt(Integer::parseInt).toArray();
  }

  /**
   * A write that fails after the output check passed leaves no partial file. A lone surrogate
   * cannot be encoded, so the write fails once the file exists.
   */
  @Test
  public void aFailedWriteLeavesNoFile() throws Exception {
    Path out = Files.createTempDirectory("cli-errors").resolve("out.txt");
    CliChecks.checkOutput(out.toString());
    try {
      CliChecks.writeOutput(out.toString(), "1,2\n\uD800x\n");
      throw new AssertionError("the write did not fail");
    }
    catch (IOException e) {
      String prefix = "cannot write output file " + out + ": ";
      assertTrue(e.getMessage(), e.getMessage().startsWith(prefix));
    }
    assertFalse("left a partial file", Files.exists(out));
  }

  /**
   * A grid point whose PAA size equals the window is sampled; the grid skips only a PAA size
   * larger than the window.
   */
  @Test(timeout = 240000)
  public void rulePrunerPrinterSamplesPaaEqualToTheWindow() throws Exception {
    Path dir = Files.createTempDirectory("cli-errors");
    File out = dir.resolve("out.txt").toFile();
    Result r = TestCliOptionsExit.run(RulePrunerPrinter.class, "-d", DATA, "-o", out.getPath(),
        "-b", "10 10 1 5 15 5 3 3 1");
    assertEquals(String.join("\n", r.stderr), 0, r.exitCode);
    assertEquals(Arrays.asList("10,5,3", "10,10,3"), TestCliOptionsExit.sampledPoints(out));
  }

}
