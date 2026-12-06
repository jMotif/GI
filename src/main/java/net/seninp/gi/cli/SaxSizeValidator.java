package net.seninp.gi.cli;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Checks TS2Grammar's {@code -w}, {@code -p} and {@code -a} while parsing, with the bounds of
 * RulePrunerPrinter's {@code -b} grid (GridBoundariesValidator): window size at least 2, PAA size
 * at least 1, alphabet size in 2..20. {@link #checkPaaFitsWindow(int, int)} checks the two sizes
 * together once both are parsed.
 */
public final class SaxSizeValidator {

  private SaxSizeValidator() {
    assert true;
  }

  /** The window size: a 1-point window z-normalizes to 0, so every word is the same. */
  public static final class Window implements IValueValidator<Integer> {
    @Override
    public void validate(String name, Integer value) throws ParameterException {
      if (value < 2) {
        throw new ParameterException("the window size must be at least 2, got " + value);
      }
    }
  }

  /** The PAA size: jmotif-sax 2.0.3 wrote a grammar of R0 only at PAA size 0. */
  public static final class Paa implements IValueValidator<Integer> {
    @Override
    public void validate(String name, Integer value) throws ParameterException {
      if (value < 1) {
        throw new ParameterException("the PAA size must be at least 1, got " + value);
      }
    }
  }

  /** The alphabet size: NormalAlphabet has cuts for 2 to 20 letters. */
  public static final class Alphabet implements IValueValidator<Integer> {
    @Override
    public void validate(String name, Integer value) throws ParameterException {
      if (value < 2 || value > 20) {
        throw new ParameterException("the alphabet size must be in 2..20, the range"
            + " NormalAlphabet supports, got " + value);
      }
    }
  }

  /**
   * Checks that the PAA size does not exceed the window size; jmotif-sax fails on such a pair
   * with a message about the series.
   *
   * @param windowSize the window size.
   * @param paaSize the PAA size.
   * @throws ParameterException if the PAA size exceeds the window size.
   */
  public static void checkPaaFitsWindow(int windowSize, int paaSize) {
    if (paaSize > windowSize) {
      throw new ParameterException(
          "the PAA size " + paaSize + " exceeds the window size " + windowSize);
    }
  }

}
