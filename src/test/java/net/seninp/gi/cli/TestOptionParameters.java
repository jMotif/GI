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
 * The CLIs reject an argument they do not know while parsing, read --help, and RulePrunerPrinter
 * checks -b and --subsample while parsing. Before, JCommander put unknown arguments into an
 * unused list and the CLIs ran on their defaults.
 */
public class TestOptionParameters {

  private static final String GRID = "10 100 10 10 50 10 2 12 2";

  @After
  public void restoreDefaults() {
    // the parameter fields are static; later tests expect the defaults
    TS2GrammarParameters.SAX_NORM_THRESHOLD = 0.01;
    RulePrunerParameters.SAX_NORM_THRESHOLD = 0.01;
    RulePrunerParameters.GRID_BOUNDARIES = GRID;
    RulePrunerParameters.SUBSAMPLING_FRACTION = Double.NaN;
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
    new JCommander(none).parse("--threshold", "0.05");
    assertFalse(none.help);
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
        { "10 100 10 10 50 10 2 22 1", "the grid visits alphabet sizes 2..21, outside 2..20,"
            + " the range NormalAlphabet supports: \"10 100 10 10 50 10 2 22 1\"" },
        // the maxima are exclusive: a minimum equal to its maximum visits no point
        { "100 100 10 4 5 1 4 5 1", "the window minimum 100 equals its maximum, which is"
            + " exclusive, so the grid is empty: \"100 100 10 4 5 1 4 5 1\"" },
        { "100 130 10 4 4 1 4 5 1", "the PAA minimum 4 equals its maximum, which is exclusive,"
            + " so the grid is empty: \"100 130 10 4 4 1 4 5 1\"" },
        { "100 130 10 4 5 1 4 4 1", "the alphabet minimum 4 equals its maximum, which is"
            + " exclusive, so the grid is empty: \"100 130 10 4 5 1 4 4 1\"" },
        { "100 130 10 4 5 1 25 25 1", "the alphabet minimum 25 equals its maximum, which is"
            + " exclusive, so the grid is empty: \"100 130 10 4 5 1 25 25 1\"" },
        { "100 130 10 4 5 1 25 26 1", "the grid visits alphabet sizes 25..25, outside 2..20,"
            + " the range NormalAlphabet supports: \"100 130 10 4 5 1 25 26 1\"" },
        { "100 130 10 0 5 1 4 5 1",
            "the PAA minimum must be at least 1, got 0: \"100 130 10 0 5 1 4 5 1\"" },
        { "100 130 10 -2 5 1 4 5 1",
            "the PAA minimum must be at least 1, got -2: \"100 130 10 -2 5 1 4 5 1\"" },
        { "1 130 10 1 5 1 4 5 1",
            "the window minimum must be at least 2, got 1: \"1 130 10 1 5 1 4 5 1\"" },
        { "-10 130 10 4 5 1 4 5 1",
            "the window minimum must be at least 2, got -10: \"-10 130 10 4 5 1 4 5 1\"" },
        { "100 130 10 4 5 1 -3 5 1", "the grid visits alphabet sizes -3..4, outside 2..20,"
            + " the range NormalAlphabet supports: \"100 130 10 4 5 1 -3 5 1\"" } };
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
        "2 3 1 1 2 1 2 3 1" }) {
      new JCommander(new RulePrunerParameters()).parse("-b", grid);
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
      new JCommander(new RulePrunerParameters()).parse("--subsample", f);
      assertEquals(Double.parseDouble(f), RulePrunerParameters.SUBSAMPLING_FRACTION, 0.0);
    }
  }

}
