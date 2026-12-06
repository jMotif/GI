package net.seninp.gi;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.fail;
import org.junit.Test;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.gi.rulepruner.RulePruner;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;

/**
 * GI's library entry points that take a raw series hand it to jmotif-sax, which imputes NaN and
 * rejects infinite values from 2.1.0 on (GI-A2-02, GI-A2-11). A series with NaN gives the same
 * results as the same series with each NaN filled by hand with the documented rule: a straight
 * line between the neighbours of a run, the nearest value before the first and after the last
 * valid value.
 */
public class TestRawSeriesInput {

  private static final int W = 30;
  private static final int P = 4;
  private static final int A = 4;
  private static final NumerosityReductionStrategy NR = NumerosityReductionStrategy.EXACT;
  private static final double T = 0.01;

  private static double[] sine() {
    double[] x = new double[400];
    for (int i = 0; i < x.length; i++) {
      x[i] = Math.sin(i / 5.0);
    }
    return x;
  }

  /** NaN at 100 and 101, at 0 to 49 and at 350 to 399. */
  private static double[] withNaN() {
    double[] x = sine();
    x[100] = Double.NaN;
    x[101] = Double.NaN;
    for (int i = 0; i < 50; i++) {
      x[i] = Double.NaN;
      x[350 + i] = Double.NaN;
    }
    return x;
  }

  /** withNaN() filled by hand, with the expression jmotif-sax, jmotif-R and saxpy use. */
  private static double[] filledByHand() {
    double[] x = sine();
    double x0 = x[99];
    double x1 = x[102];
    x[100] = x0 + (x1 - x0) * (double) (100 - 99) / (double) (102 - 99);
    x[101] = x0 + (x1 - x0) * (double) (101 - 99) / (double) (102 - 99);
    for (int i = 0; i < 50; i++) {
      x[i] = x[50];
      x[350 + i] = x[349];
    }
    return x;
  }

  private static String dump(GrammarRules rules) {
    StringBuilder sb = new StringBuilder();
    for (GrammarRuleRecord r : rules) {
      sb.append(r.getRuleName()).append(" -> ").append(r.getRuleString()).append(" : ")
          .append(r.getExpandedRuleString()).append(' ').append(r.getOccurrences());
      for (RuleInterval ri : r.getRuleIntervals()) {
        sb.append(" [").append(ri.getStart()).append(", ").append(ri.getEnd()).append(')');
      }
      sb.append('\n');
    }
    return sb.toString();
  }

  @Test
  public void testSequiturImputesNaN() throws Exception {
    double[] x = withNaN();
    double[] copy = x.clone();
    String got = dump(SequiturFactory.series2SequiturRules(x, W, P, A, NR, T));
    assertEquals(dump(SequiturFactory.series2SequiturRules(filledByHand(), W, P, A, NR, T)), got);
    assertArrayEquals("the caller's array is not modified", copy, x, 0.0);
  }

  @Test
  public void testRulePrunerImputesNaN() throws Exception {
    for (GIAlgorithm g : new GIAlgorithm[] { GIAlgorithm.SEQUITUR, GIAlgorithm.REPAIR }) {
      double ad = new RulePruner(withNaN()).sample(W, P, A, g, NR, T).getApproxDist();
      assertFalse(g + ": approxDist " + ad, Double.isNaN(ad));
      assertEquals(g.toString(), new RulePruner(filledByHand()).sample(W, P, A, g, NR, T).toString(),
          new RulePruner(withNaN()).sample(W, P, A, g, NR, T).toString());
    }
  }

  @Test
  public void testInfinityIsRejected() throws Exception {
    for (double inf : new double[] { Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY }) {
      double[] x = sine();
      x[100] = inf;
      String expected = "series must be finite, got " + (inf > 0 ? "Inf" : "-Inf") + " at index 100";
      try {
        SequiturFactory.series2SequiturRules(x, W, P, A, NR, T);
        fail("series2SequiturRules accepted " + inf);
      }
      catch (IllegalArgumentException e) {
        assertEquals(expected, e.getMessage());
      }
      try {
        new RulePruner(x).sample(W, P, A, GIAlgorithm.SEQUITUR, NR, T);
        fail("RulePruner.sample accepted " + inf);
      }
      catch (IllegalArgumentException e) {
        assertEquals(expected, e.getMessage());
      }
    }
  }

  @Test
  public void testAllNaNIsRejected() throws Exception {
    double[] x = new double[400];
    java.util.Arrays.fill(x, Double.NaN);
    try {
      SequiturFactory.series2SequiturRules(x, W, P, A, NR, T);
      fail("series2SequiturRules accepted a series of NaN only");
    }
    catch (IllegalArgumentException e) {
      assertNotEquals(-1, e.getMessage().indexOf("are NaN"));
    }
  }

}
