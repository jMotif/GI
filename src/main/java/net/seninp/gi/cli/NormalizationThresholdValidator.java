package net.seninp.gi.cli;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Rejects a z-normalization threshold that is not a number greater than 0 (0, negative values
 * and NaN), so the CLIs report the bad value instead of passing it on to jmotif-sax. At 0 or
 * below a flat window passes the standard-deviation test and is divided by zero. +Infinity is
 * accepted: every window then normalizes to zeros.
 */
public class NormalizationThresholdValidator implements IValueValidator<Double> {

  /**
   * The error message for a rejected threshold.
   *
   * @param threshold the rejected value.
   * @return the message.
   */
  static String message(double threshold) {
    return "normalization threshold must be > 0, got " + threshold;
  }

  @Override
  public void validate(String name, Double value) throws ParameterException {
    // !(t > 0) also rejects NaN
    if (!(value > 0)) {
      throw new ParameterException(message(value));
    }
  }

}
