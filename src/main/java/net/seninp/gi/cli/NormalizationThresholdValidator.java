package net.seninp.gi.cli;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Rejects a z-normalization threshold that is not a finite number greater than 0 (0, negative
 * values, NaN and +Infinity), so the CLIs report the bad value instead of passing it on to
 * jmotif-sax. At 0 or below a flat window passes the standard-deviation test and is divided by
 * zero; at +Infinity every window normalizes to zeros, so every SAX word is the same. The message
 * is the same for every rejected value.
 */
public class NormalizationThresholdValidator implements IValueValidator<Double> {

  /**
   * The error message for a rejected threshold.
   *
   * @param threshold the rejected value.
   * @return the message.
   */
  static String message(double threshold) {
    return "normalization threshold must be finite and > 0, got " + threshold;
  }

  @Override
  public void validate(String name, Double value) throws ParameterException {
    // !(t > 0) also rejects NaN and -Infinity
    if (!(value > 0) || Double.isInfinite(value)) {
      throw new ParameterException(message(value));
    }
  }

}
