package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import org.junit.Test;

/**
 * RulePrunerPrinter checks the -b grid against the series once it is read: the largest window the
 * grid visits must fit the series, or the part --subsample keeps. The maxima are inclusive. The
 * messages are GrammarViz's (GrammarVizAnomaly.checkGridFitsSeries).
 */
public class TestGridFitsSeries {

  private static void assertRejected(String grid, int length, double fraction, String message) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> GridBoundariesValidator.checkGridFitsSeries(
            GridBoundariesValidator.toBoundaries(grid), length, fraction));
    assertEquals(message, e.getMessage());
  }

  private static void assertAccepted(String grid, int length, double fraction) {
    GridBoundariesValidator.checkGridFitsSeries(GridBoundariesValidator.toBoundaries(grid), length,
        fraction);
  }

  @Test
  public void lastVisitedIncludesTheMaximum() {
    assertEquals(100, GridBoundariesValidator.lastVisited(10, 100, 10));
    assertEquals(90, GridBoundariesValidator.lastVisited(10, 99, 10));
    assertEquals(100, GridBoundariesValidator.lastVisited(100, 100, 10));
    assertEquals(20, GridBoundariesValidator.lastVisited(2, 21, 2));
    assertEquals(Integer.MAX_VALUE,
        GridBoundariesValidator.lastVisited(1, Integer.MAX_VALUE, Integer.MAX_VALUE - 1));
    // max - min does not fit an int
    assertEquals(Integer.MAX_VALUE - 1,
        GridBoundariesValidator.lastVisited(-4, Integer.MAX_VALUE, 2));
  }

  @Test
  public void gridWindowsLongerThanTheSeriesAreRejected() {
    assertRejected("2000 2400 100 4 5 1 3 4 1", 2299, Double.NaN,
        "the grid visits window sizes up to 2400, which exceeds the series length 2299");
    // the maximum is visited: 2300 > 2299
    assertRejected("2200 2300 100 4 5 1 3 4 1", 2299, Double.NaN,
        "the grid visits window sizes up to 2300, which exceeds the series length 2299");
    assertAccepted("2200 2299 100 4 5 1 3 4 1", 2299, Double.NaN);
    assertAccepted("2299 2299 100 4 5 1 3 4 1", 2299, Double.NaN);
  }

  @Test
  public void gridWindowsLongerThanTheSubsampleAreRejected() {
    // 0.25 of 2,299 keeps round(574.75) = 575 points
    assertRejected("10 600 10 4 5 1 3 4 1", 2299, 0.25,
        "the grid visits window sizes up to 600, which exceeds the 575 points --subsample 0.25"
            + " keeps of 2299");
    // windows 10, 60, ..., 560 fit; 610 is past the maximum
    assertAccepted("10 600 50 4 5 1 3 4 1", 2299, 0.25);
    // a window as long as the sample fits
    assertAccepted("575 575 1 4 5 1 3 4 1", 2299, 0.25);
    assertRejected("576 576 1 4 5 1 3 4 1", 2299, 0.25,
        "the grid visits window sizes up to 576, which exceeds the 575 points --subsample 0.25"
            + " keeps of 2299");
    // 2.2e-4 of 2,299 keeps 1 point
    assertRejected("10 100 30 2 8 3 2 8 3", 2299, 2.2e-4,
        "the grid visits window sizes up to 100, which exceeds the 1 point --subsample 2.2E-4"
            + " keeps of 2299");
  }

  @Test
  public void anEmptySeriesIsRejected() {
    assertRejected("2 3 1 1 2 1 2 3 1", 0, Double.NaN, "the series is empty");
    assertRejected("2 3 1 1 2 1 2 3 1", 0, 0.5, "the series is empty");
    // one point is not empty: the window check names it (kills the mutant seriesLength <= 1)
    assertRejected("2 3 1 1 2 1 2 3 1", 1, Double.NaN,
        "the grid visits window sizes up to 3, which exceeds the series length 1");
  }

  @Test
  public void aSubsampleOfNoPointsIsRejected() {
    assertRejected("10 100 30 2 8 3 2 8 3", 2299, 1e-9,
        "--subsample 1.0E-9 keeps 0 of the 2299 points");
  }

}
