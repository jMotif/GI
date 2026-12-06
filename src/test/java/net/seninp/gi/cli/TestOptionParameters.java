package net.seninp.gi.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Test;
import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import net.seninp.gi.rulepruner.RulePrunerParameters;

/**
 * The CLIs reject an argument they do not know while parsing, read --help, require -d and -o, and
 * RulePrunerPrinter checks -b and --subsample while parsing. Before, JCommander put unknown
 * arguments into an unused list and the CLIs ran on their defaults.
 */
public class TestOptionParameters {

  private static final String GRID = "10 100 10 10 50 10 2 12 2";

  /** -d and -o, which both CLIs require. */
  private static final String[] REQUIRED = { "-d", "in.txt", "-o", "out.txt" };

  @After
  public void restoreDefaults() {
    // the parameter fields are static; later tests expect the defaults
    TS2GrammarParameters.SAX_NORM_THRESHOLD = 0.01;
    TS2GrammarParameters.IN_FILE = null;
    TS2GrammarParameters.OUT_FILE = null;
    TS2GrammarParameters.SAX_WINDOW_SIZE = 30;
    TS2GrammarParameters.SAX_PAA_SIZE = 6;
    TS2GrammarParameters.SAX_ALPHABET_SIZE = 4;
    RulePrunerParameters.SAX_NORM_THRESHOLD = 0.01;
    RulePrunerParameters.IN_FILE = null;
    RulePrunerParameters.OUT_FILE = null;
    RulePrunerParameters.GRID_BOUNDARIES = GRID;
    RulePrunerParameters.SUBSAMPLING_FRACTION = Double.NaN;
  }

  /** Parses -d, -o and the given arguments, as the CLIs do. */
  static void parse(Object params, String... args) {
    String[] all = new String[REQUIRED.length + args.length];
    System.arraycopy(REQUIRED, 0, all, 0, REQUIRED.length);
    System.arraycopy(args, 0, all, REQUIRED.length, args.length);
    new JCommander(params).parse(all);
  }

  private static void assertRejected(Object params, String message, String... args) {
    ParameterException e = assertThrows(ParameterException.class,
        () -> new JCommander(params).parse(args));
    assertEquals(message, e.getMessage());
  }

  @Test
  public void unknownArgumentsAreRejected() {
    for (Object params : new Object[] { new TS2GrammarParameters(),
        new RulePrunerParameters() }) {
      assertRejected(params, "unknown option: --bogus", "--bogus", "5");
      assertRejected(params, "unknown option: -x", "-x");
      assertRejected(params, "unexpected argument: stray", "--threshold", "0.05", "stray");
      // JCommander reads "--threshold 0.5" only; before, this form was dropped silently
      assertRejected(params, "unknown option: --threshold=0.5", "--threshold=0.5");
    }
  }

  @Test
  public void helpIsRead() {
    TS2GrammarParameters ts2g = new TS2GrammarParameters();
    new JCommander(ts2g).parse("--help");
    assertTrue(ts2g.help);
    RulePrunerParameters rpp = new RulePrunerParameters();
    new JCommander(rpp).parse("-h");
    assertTrue(rpp.help);
    RulePrunerParameters none = new RulePrunerParameters();
    parse(none, "--threshold", "0.05");
    assertFalse(none.help);
  }

  /**
   * -d and -o are required, so a command line without them stops while parsing; before, the CLIs
   * ran and ended in a NullPointerException. --help still parses without them.
   */
  @Test
  public void inputAndOutputAreRequired() {
    assertRejected(new TS2GrammarParameters(),
        "The following option is required: [--data_out | -o]", "-d", "in.txt");
    assertRejected(new TS2GrammarParameters(),
        "The following option is required: [--data_in | -d]", "-o", "out.txt");
    assertRejected(new RulePrunerParameters(), "The following option is required: [--out | -o]",
        "-d", "in.txt");
    assertRejected(new RulePrunerParameters(), "The following option is required: [--data | -d]",
        "-o", "out.txt", "-b", GRID);
    assertRejected(new RulePrunerParameters(),
        "The following options are required: [--data | -d], [--out | -o]", "--threshold", "0.05");
    parse(new TS2GrammarParameters());
    assertEquals("in.txt", TS2GrammarParameters.IN_FILE);
    assertEquals("out.txt", TS2GrammarParameters.OUT_FILE);
    parse(new RulePrunerParameters());
    assertEquals("in.txt", RulePrunerParameters.IN_FILE);
    assertEquals("out.txt", RulePrunerParameters.OUT_FILE);
  }

  @Test
  public void badGridIsRejected() {
    String[][] cases = {
        { "10 20", "the grid boundaries must contain exactly 9 whitespace-separated integers,"
            + " got 2: \"10 20\"" },
        { "10 100 10 10 50 10 2 12 2 7", "the grid boundaries must contain exactly 9"
            + " whitespace-separated integers, got 10: \"10 100 10 10 50 10 2 12 2 7\"" },
        { "10 100 x 10 50 10 2 12 2", "grid boundary #3 is not an integer: \"x\"" },
        { "10 100 0 10 50 10 2 12 2",
            "the window step must be positive, got 0: \"10 100 0 10 50 10 2 12 2\"" },
        { "10 100 10 10 50 -1 2 12 2",
            "the PAA step must be positive, got -1: \"10 100 10 10 50 -1 2 12 2\"" },
        { "10 100 10 10 50 10 2 12 0",
            "the alphabet step must be positive, got 0: \"10 100 10 10 50 10 2 12 0\"" },
        { "100 10 10 10 50 10 2 12 2",
            "the window minimum 100 exceeds its maximum 10: \"100 10 10 10 50 10 2 12 2\"" },
        { "10 100 10 10 50 10 1 12 2", "the grid visits alphabet sizes 1..11, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 100 10 10 50 10 1 12 2\"" },
        { "10 100 10 10 50 10 2 30 9", "the grid visits alphabet sizes 2..29, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 100 10 10 50 10 2 30 9\"" },
        // the maxima are inclusive: 2 to 21 visits 21
        { "10 100 10 10 50 10 2 21 1", "the grid visits alphabet sizes 2..21, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 100 10 10 50 10 2 21 1\"" },
        { "10 100 10 10 50 10 2 22 1", "the grid visits alphabet sizes 2..22, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 100 10 10 50 10 2 22 1\"" },
        // a minimum equal to its maximum visits that one value
        { "100 130 10 4 5 1 25 25 1", "the grid visits alphabet sizes 25..25, outside 2..20,"
            + " the range NormalAlphabet supports: \"100 130 10 4 5 1 25 25 1\"" },
        { "100 130 10 4 5 1 25 26 1", "the grid visits alphabet sizes 25..26, outside 2..20,"
            + " the range NormalAlphabet supports: \"100 130 10 4 5 1 25 26 1\"" },
        { "100 130 10 0 5 1 4 5 1",
            "the PAA minimum must be at least 1, got 0: \"100 130 10 0 5 1 4 5 1\"" },
        { "100 130 10 -2 5 1 4 5 1",
            "the PAA minimum must be at least 1, got -2: \"100 130 10 -2 5 1 4 5 1\"" },
        { "1 130 10 1 5 1 4 5 1",
            "the window minimum must be at least 2, got 1: \"1 130 10 1 5 1 4 5 1\"" },
        { "-10 130 10 4 5 1 4 5 1",
            "the window minimum must be at least 2, got -10: \"-10 130 10 4 5 1 4 5 1\"" },
        { "100 130 10 4 5 1 -3 5 1", "the grid visits alphabet sizes -3..5, outside 2..20,"
            + " the range NormalAlphabet supports: \"100 130 10 4 5 1 -3 5 1\"" },
        // every PAA size exceeds every window size, so the grid would skip every point
        { "10 20 10 30 40 10 2 5 1", "the PAA minimum 30 exceeds the largest window size 20,"
            + " so the grid samples no point: \"10 20 10 30 40 10 2 5 1\"" },
        // windows 10 and 20; 25 is not visited
        { "10 25 10 21 40 1 2 5 1", "the PAA minimum 21 exceeds the largest window size 20,"
            + " so the grid samples no point: \"10 25 10 21 40 1 2 5 1\"" },
        { "2300 2310 10 2400 2410 10 3 5 1", "the PAA minimum 2400 exceeds the largest window"
            + " size 2310, so the grid samples no point: \"2300 2310 10 2400 2410 10 3 5 1\"" },
        // a fault found earlier wins: here the alphabet range
        { "10 20 10 30 40 10 2 22 1", "the grid visits alphabet sizes 2..22, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 20 10 30 40 10 2 22 1\"" } };
    for (String[] c : cases) {
      assertRejected(new RulePrunerParameters(), c[1], "-b", c[0]);
      assertEquals(GRID, RulePrunerParameters.GRID_BOUNDARIES);
    }
  }

  @Test
  public void goodGridIsAccepted() {
    // each grid samples at least one point
    for (String grid : new String[] { "10 100 30 2 8 3 2 8 3",
        // a tab and extra spaces between the values; window 2, PAA 1, alphabet 7
        " 2 3 3\t1 2 6 7 8 9 ",
        // the largest alphabet, 20
        "10 100 10 10 50 10 2 21 2",
        // the smallest grid: window 2, PAA 1 and alphabet 2 only
        "2 3 1 1 2 1 2 3 1",
        // the maxima are inclusive: one value per axis, window 100, PAA 4 and alphabet 4
        "100 100 10 4 4 1 4 4 1",
        // window 2 and PAA 1 to 2: PAA 2 equals the window
        "2 2 1 1 2 1 2 2 1",
        // the largest alphabet, 20, as a maximum
        "10 100 10 10 50 10 2 20 1",
        // window 20 is visited, so PAA 20 can be sampled
        "10 20 10 20 40 1 2 5 1" }) {
      parse(new RulePrunerParameters(), "-b", grid);
      assertEquals(grid, RulePrunerParameters.GRID_BOUNDARIES);
    }
  }

  @Test
  public void subsampleOutsideZeroToOneIsRejected() {
    for (String f : new String[] { "2", "1.01", "0", "-0.5" }) {
      assertRejected(new RulePrunerParameters(),
          "--subsample must be a fraction in (0, 1], got " + Double.parseDouble(f), "--subsample",
          f);
      assertTrue(Double.isNaN(RulePrunerParameters.SUBSAMPLING_FRACTION));
    }
    for (String f : new String[] { "0.5", "1", "1e-9" }) {
      parse(new RulePrunerParameters(), "--subsample", f);
      assertEquals(Double.parseDouble(f), RulePrunerParameters.SUBSAMPLING_FRACTION, 0.0);
    }
  }

  /**
   * TS2Grammar checks -w, -p and -a while parsing, with the -b grid's bounds, and the PAA size
   * against the window once both are parsed. Before, -p 0 wrote a grammar of R0 only with exit 0,
   * and the other values ended in a jmotif-sax stack trace.
   */
  @Test
  public void ts2GrammarSizesAreChecked() {
    String[][] cases = { { "-w", "1", "the window size must be at least 2, got 1" },
        { "-w", "0", "the window size must be at least 2, got 0" },
        { "--window_size", "-5", "the window size must be at least 2, got -5" },
        { "-p", "0", "the PAA size must be at least 1, got 0" },
        { "--word_size", "-1", "the PAA size must be at least 1, got -1" },
        { "-a", "1",
            "the alphabet size must be in 2..20, the range NormalAlphabet supports, got 1" },
        { "--alphabet_size", "21",
            "the alphabet size must be in 2..20, the range NormalAlphabet supports, got 21" } };
    for (String[] c : cases) {
      assertRejected(new TS2GrammarParameters(), c[2], "-d", "in.txt", "-o", "out.txt", c[0],
          c[1]);
    }
    parse(new TS2GrammarParameters(), "-w", "2", "-p", "1", "-a", "2");
    assertEquals(2, TS2GrammarParameters.SAX_WINDOW_SIZE);
    assertEquals(1, TS2GrammarParameters.SAX_PAA_SIZE);
    assertEquals(2, TS2GrammarParameters.SAX_ALPHABET_SIZE);
    parse(new TS2GrammarParameters(), "-a", "20");
    assertEquals(20, TS2GrammarParameters.SAX_ALPHABET_SIZE);
    ParameterException e = assertThrows(ParameterException.class,
        () -> SaxSizeValidator.checkPaaFitsWindow(10, 11));
    assertEquals("the PAA size 11 exceeds the window size 10", e.getMessage());
    // PAA equal to the window is a valid pair
    SaxSizeValidator.checkPaaFitsWindow(10, 10);
  }

}
