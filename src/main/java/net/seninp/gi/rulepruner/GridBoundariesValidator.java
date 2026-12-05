package net.seninp.gi.rulepruner;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Checks RulePrunerPrinter's {@code -b} grid while parsing, so a bad grid stops the CLI before it
 * reads the data. The checks and messages are GrammarViz's (GrammarVizAnomaly.toBoundaries).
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
   * sampled: every step is positive, no minimum exceeds its maximum, and every alphabet size the
   * grid visits is in 2..20, the range NormalAlphabet supports. The maxima are exclusive.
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
    for (int k = 0; k < 3; k++) {
      int min = res[3 * k];
      int max = res[3 * k + 1];
      int step = res[3 * k + 2];
      if (step <= 0) {
        // a step of 0 or less never reaches the maximum: the grid loop would not end
        throw new IllegalArgumentException(
            "the " + names[k] + " step must be positive, got " + step + ": \"" + str + "\"");
      }
      if (min > max) {
        throw new IllegalArgumentException("the " + names[k] + " minimum " + min
            + " exceeds its maximum " + max + ": \"" + str + "\"");
      }
    }
    int aMin = res[6];
    int aMax = res[7];
    int aStep = res[8];
    if (aMin < aMax) {
      int aLast = aMin + (aMax - 1 - aMin) / aStep * aStep;
      if (aMin < 2 || aLast > 20) {
        throw new IllegalArgumentException("the grid visits alphabet sizes " + aMin + ".." + aLast
            + ", outside 2..20, the range NormalAlphabet supports: \"" + str + "\"");
      }
    }
    return res;
  }

}
