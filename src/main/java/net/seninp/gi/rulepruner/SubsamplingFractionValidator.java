package net.seninp.gi.rulepruner;

import com.beust.jcommander.IValueValidator;
import com.beust.jcommander.ParameterException;

/**
 * Checks RulePrunerPrinter's {@code --subsample} while parsing: NaN (not set) or a value in
 * (0, 1]. Above 1 the CLI sampled the series padded with zeros; at 0 or below it had nothing to
 * sample. The message is GrammarViz's.
 */
public class SubsamplingFractionValidator implements IValueValidator<Double> {

  @Override
  public void validate(String name, Double fraction) throws ParameterException {
    if (!Double.isNaN(fraction) && !(fraction > 0 && fraction <= 1)) {
      throw new ParameterException("--subsample must be a fraction in (0, 1], got " + fraction);
    }
  }

}
