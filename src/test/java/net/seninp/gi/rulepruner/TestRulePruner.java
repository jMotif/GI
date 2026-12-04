package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import java.util.ArrayList;
import org.junit.BeforeClass;
import org.junit.Test;
import net.seninp.gi.GIAlgorithm;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * test the paper's example.
 * 
 * @author psenin
 *
 */
public class TestRulePruner {

  private static SAXRecords recs = new SAXRecords();

  private static GrammarRules grammar = new GrammarRules();

  @BeforeClass
  public static void setUpBeforeClass() throws Exception {

    {
      GrammarRuleRecord r2 = new GrammarRuleRecord();
      r2.setRuleNumber(2);

      r2.setExpandedRuleString("abc abc");
      r2.setRuleString("abc abc");

      ArrayList<RuleInterval> intervals2 = new ArrayList<RuleInterval>();
      intervals2.add(new RuleInterval(0, 1));
      intervals2.add(new RuleInterval(4, 5));
      r2.setRuleIntervals(intervals2);

      r2.setOccurrences(new int[] { 0, 4 });

      grammar.addRule(r2);
    }

    {
      GrammarRuleRecord r1 = new GrammarRuleRecord();
      r1.setRuleNumber(1);

      r1.setExpandedRuleString("abc abc cba");
      r1.setRuleString("R2 abc");

      ArrayList<RuleInterval> intervals1 = new ArrayList<RuleInterval>();
      intervals1.add(new RuleInterval(0, 2));
      intervals1.add(new RuleInterval(4, 6));
      r1.setRuleIntervals(intervals1);

      r1.setOccurrences(new int[] { 0, 4 });

      grammar.addRule(r1);
    }

    {
      GrammarRuleRecord r0 = new GrammarRuleRecord();
      r0.setRuleNumber(0);

      r0.setExpandedRuleString("abc abc cba xxx abc abc cba");
      r0.setRuleString("R1 xxx R1");

      ArrayList<RuleInterval> intervals0 = new ArrayList<RuleInterval>();
      intervals0.add(new RuleInterval(0, 7));
      r0.setRuleIntervals(intervals0);

      grammar.addRule(r0);

      r0.setOccurrences(new int[] { 0 });

    }

    recs.add("abc".toCharArray(), 0);
    recs.add("abc".toCharArray(), 1);
    recs.add("cba".toCharArray(), 2);
    recs.add("XXX".toCharArray(), 3);
    recs.add("abc".toCharArray(), 4);
    recs.add("abc".toCharArray(), 5);
    recs.add("cba".toCharArray(), 6);

  }

  @Test
  public void test() {

    assertEquals(Integer.valueOf(24), RulePrunerFactory.computeGrammarSize(grammar, 3));

    // System.out.println("Raw grammar of size " + RulePrunerFactory.computeGrammarSize(grammar,
    // 3));

    // System.out.println(grammar.toString());

    GrammarRules prunedGrammar = RulePrunerFactory.performPruning(new double[7], grammar);
    // System.out.println(
    // "Pruned grammar of size " + RulePrunerFactory.computeGrammarSize(prunedGrammar, 3));
    // System.out.println(prunedGrammar.toString());

    assertEquals(Integer.valueOf(20), RulePrunerFactory.computeGrammarSize(prunedGrammar, 3));
  }

  /**
   * sample() must compute the approximation distance with the threshold it is given, not with
   * the CLI's static RulePrunerParameters.SAX_NORM_THRESHOLD (0.01).
   */
  @Test
  public void testSampleUsesGivenThreshold() throws Exception {
    // a sine whose second half has amplitude 0.03: windows there have SD about 0.021, between
    // the thresholds 0.01 and 0.05, so they are z-normalized at 0.01 and set to zeros at 0.05
    double[] ts = new double[300];
    for (int i = 0; i < ts.length; i++) {
      double amplitude = i < 150 ? 1.0 : 0.03;
      ts[i] = amplitude * Math.sin(2 * Math.PI * i / 25.0);
    }
    int w = 30;
    int p = 5;
    int a = 4;
    double threshold = 0.05;

    SAXProcessor sp = new SAXProcessor();
    double expected = sp.approximationDistancePAA(ts, w, p, threshold)
        + sp.approximationDistanceAlphabet(ts, w, p, a, threshold);
    double atCliDefault = sp.approximationDistancePAA(ts, w, p, 0.01)
        + sp.approximationDistanceAlphabet(ts, w, p, a, 0.01);
    assertNotEquals("the data must separate the two thresholds", atCliDefault, expected, 1e-6);

    SampledPoint res = new RulePruner(ts).sample(w, p, a, GIAlgorithm.REPAIR,
        NumerosityReductionStrategy.EXACT, threshold);
    assertEquals(expected, res.getApproxDist(), 1e-12);
  }

}
