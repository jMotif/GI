package net.seninp.gi.rulepruner;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Checks RulePrunerPrinter's {@code -b} grid while parsing, so a bad grid stops the CLI before it
 * reads the data, and checks the grid against the series once it is read. The maxima are
 * inclusive: a grid visits {@code min, min + step, ...} up to and including the largest value
 * that does not exceed its maximum. The step, order and alphabet checks and messages are
 * GrammarViz's (GrammarVizAnomaly.toBoundaries), and so are the series checks
 * (GrammarVizAnomaly.checkGridFitsSeries); the lowest-minimum and PAA-versus-window checks are
 * GI's.
 */
public class GridBoundariesValidator implements IValueValidator<String> {

  @Override
  public void validate(String name, String value) throws ParameterException {
    try {
      toBoundaries(value);
    }
    catch (IllegalArgumentException e) {
      throw new ParameterException(e.getMessage());
    }
  }

  /**
   * Converts a param string to boundaries array and checks that the grid it describes can be
   * sampled: every step is positive, the window minimum is at least 2 and the PAA minimum at least
   * 1, no minimum exceeds its maximum, every alphabet size the grid visits is in 2..20, the range
   * NormalAlphabet supports, and the PAA minimum does not exceed the largest window size, since
   * the grid skips a PAA size larger than the window. The maxima are inclusive, so a minimum
   * equal to its maximum gives one value.
   *
   * @param str nine whitespace-separated integers, Wmin Wmax Wstep Pmin Pmax Pstep Amin Amax Astep.
   * @return the nine integers.
   * @throws IllegalArgumentException if the string is malformed or the grid is invalid.
   */
  static int[] toBoundaries(String str) {
    if (str == null) {
      throw new IllegalArgumentException(
          "the grid boundaries must be 9 whitespace-separated integers, got null");
    }
    String[] split = str.trim().split("\\s+");
    if (split.length != 9) {
      throw new IllegalArgumentException(
          "the grid boundaries must contain exactly 9 whitespace-separated integers, got "
              + split.length + ": \"" + str + "\"");
    }
    int[] res = new int[9];
    for (int i = 0; i < 9; i++) {
      try {
        res[i] = Integer.parseInt(split[i]);
      }
      catch (NumberFormatException e) {
        throw new IllegalArgumentException(
            "grid boundary #" + (i + 1) + " is not an integer: \"" + split[i] + "\"", e);
      }
    }
    String[] names = { "window", "PAA", "alphabet" };
    // a 1-point window z-normalizes to 0, so every word is the same; jmotif-sax fails on PAA 0
    int[] lowest = { 2, 1 };
    for (int k = 0; k < 3; k++) {
      int min = res[3 * k];
      int max = res[3 * k + 1];
      int step = res[3 * k + 2];
      if (step <= 0) {
        // a step of 0 or less never reaches the maximum: the grid loop would not end
        throw new IllegalArgumentException(
            "the " + names[k] + " step must be positive, got " + step + ": \"" + str + "\"");
      }
      // the alphabet's lower bound is checked below, with its upper bound
      if (k < 2 && min < lowest[k]) {
        throw new IllegalArgumentException("the " + names[k] + " minimum must be at least "
            + lowest[k] + ", got " + min + ": \"" + str + "\"");
      }
      if (min > max) {
        throw new IllegalArgumentException("the " + names[k] + " minimum " + min
            + " exceeds its maximum " + max + ": \"" + str + "\"");
      }
    }
    int aMin = res[6];
    int aLast = lastVisited(aMin, res[7], res[8]);
    if (aMin < 2 || aLast > 20) {
      throw new IllegalArgumentException("the grid visits alphabet sizes " + aMin + ".." + aLast
          + ", outside 2..20, the range NormalAlphabet supports: \"" + str + "\"");
    }
    int wLast = lastVisited(res[0], res[1], res[2]);
    if (res[3] > wLast) {
      // every PAA size exceeds every window size, and the grid skips each such pair
      throw new IllegalArgumentException("the PAA minimum " + res[3]
          + " exceeds the largest window size " + wLast + ", so the grid samples no point: \""
          + str + "\"");
    }
    return res;
  }

  /**
   * The last value a grid loop {@code for (v = min; v <= max; v += step)} visits.
   *
   * @param min the minimum, at most max.
   * @param max the inclusive maximum.
   * @param step the step, positive.
   * @return the largest value visited.
   */
  static int lastVisited(int min, int max, int step) {
    // long: max - min overflows an int when min is negative and max large
    return (int) (min + ((long) max - min) / step * step);
  }

  /**
   * The number of points the parameters are sampled on: the whole series, or the first
   * round(length * fraction) points with --subsample.
   *
   * @param seriesLength the length of the series.
   * @param fraction the --subsample fraction, NaN if not set.
   * @return the sample length.
   */
  static int sampleLength(int seriesLength, double fraction) {
    if (Double.isNaN(fraction)) {
      return seriesLength;
    }
    return (int) Math.round(seriesLength * fraction);
  }

  /**
   * Checks the sampling grid against the loaded series: the series must not be empty,
   * --subsample must keep at least one point, and no window the grid visits may be longer than
   * the sample.
   *
   * @param bounds the grid, as {@link #toBoundaries(String)} returns it.
   * @param seriesLength the length of the series.
   * @param fraction the --subsample fraction, NaN if not set.
   * @throws IllegalArgumentException if the series or the sample is empty or a window does not
   *     fit the sample.
   */
  static void checkGridFitsSeries(int[] bounds, int seriesLength, double fraction) {
    if (seriesLength == 0) {
      // before --subsample's check, whose message would name a fraction that may not be set
      throw new IllegalArgumentException("the series is empty");
    }
    int sample = sampleLength(seriesLength, fraction);
    if (sample == 0) {
      throw new IllegalArgumentException(
          "--subsample " + fraction + " keeps 0 of the " + seriesLength + " points");
    }
    int wLast = lastVisited(bounds[0], bounds[1], bounds[2]);
    if (wLast > sample) {
      String of = Double.isNaN(fraction) ? "the series length " + seriesLength
          : "the " + sample + (sample == 1 ? " point" : " points") + " --subsample " + fraction
              + " keeps of " + seriesLength;
      throw new IllegalArgumentException(
          "the grid visits window sizes up to " + wLast + ", which exceeds " + of);
    }
  }

}
