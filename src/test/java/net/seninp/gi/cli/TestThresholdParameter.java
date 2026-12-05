package net.seninp.gi.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import org.junit.After;
import org.junit.Test;
import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import net.seninp.gi.rulepruner.RulePrunerParameters;

/**
 * The CLIs' --threshold must be a number greater than 0: 0, negative values and NaN are rejected
 * while parsing, before jmotif-sax sees them.
 */
public class TestThresholdParameter {

  private static final double DEFAULT = 0.01;

  @After
  public void restoreDefaults() {
    // the parameter fields are static; later tests expect the defaults
    TS2GrammarParameters.SAX_NORM_THRESHOLD = DEFAULT;
    RulePrunerParameters.SAX_NORM_THRESHOLD = DEFAULT;
  }

  private static void parseTS2Grammar(String threshold) {
    new JCommander(new TS2GrammarParameters()).parse("--threshold", threshold);
  }

  private static void parseRulePruner(String threshold) {
    new JCommander(new RulePrunerParameters()).parse("--threshold", threshold);
  }

  private static void assertRejected(Runnable parse, String got) {
    ParameterException e = assertThrows(ParameterException.class, parse::run);
    assertEquals("normalization threshold must be > 0, got " + got, e.getMessage());
  }

  @Test
  public void ts2GrammarRejectsZeroNegativeAndNaN() {
    assertRejected(() -> parseTS2Grammar("0"), "0.0");
    assertRejected(() -> parseTS2Grammar("-0.01"), "-0.01");
    assertRejected(() -> parseTS2Grammar("NaN"), "NaN");
    assertEquals(DEFAULT, TS2GrammarParameters.SAX_NORM_THRESHOLD, 0.0);
  }

  @Test
  public void ts2GrammarAcceptsPositiveAndInfinity() {
    parseTS2Grammar("0.05");
    assertEquals(0.05, TS2GrammarParameters.SAX_NORM_THRESHOLD, 0.0);
    parseTS2Grammar("Infinity");
    assertEquals(Double.POSITIVE_INFINITY, TS2GrammarParameters.SAX_NORM_THRESHOLD, 0.0);
  }

  @Test
  public void rulePrunerRejectsZeroNegativeAndNaN() {
    assertRejected(() -> parseRulePruner("0"), "0.0");
    assertRejected(() -> parseRulePruner("-0.01"), "-0.01");
    assertRejected(() -> parseRulePruner("NaN"), "NaN");
    assertEquals(DEFAULT, RulePrunerParameters.SAX_NORM_THRESHOLD, 0.0);
  }

  @Test
  public void rulePrunerAcceptsPositiveAndInfinity() {
    parseRulePruner("0.05");
    assertEquals(0.05, RulePrunerParameters.SAX_NORM_THRESHOLD, 0.0);
    parseRulePruner("Infinity");
    assertEquals(Double.POSITIVE_INFINITY, RulePrunerParameters.SAX_NORM_THRESHOLD, 0.0);
  }

}
