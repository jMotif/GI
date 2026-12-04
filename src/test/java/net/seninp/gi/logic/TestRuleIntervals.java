package net.seninp.gi.logic;

import static org.junit.Assert.assertEquals;
import java.util.List;
import org.junit.Test;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SAXRule;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * Sequitur and RePair map a rule occurrence onto the same time series interval: the union of all
 * windows its words stand for, 0-based, end exclusive, clamped at the series end (GI-2).
 */
public class TestRuleIntervals {

  private static final int N = 20;
  private static final int W = 4;

  /** Hand-built EXACT-style records: words at the given series positions (windows 0..16). */
  private static SAXRecords records(int[] positions, String[] words) {
    SAXRecords recs = new SAXRecords();
    for (int i = 0; i < positions.length; i++) {
      recs.add(words[i].toCharArray(), positions[i]);
    }
    return recs;
  }

  private static String intervals(GrammarRules rules, String expansion) {
    for (GrammarRuleRecord r : rules) {
      if (r.getRuleNumber() != 0 && expansion.equals(r.getExpandedRuleString().trim())) {
        return toString(r.getRuleIntervals());
      }
    }
    return "no rule " + expansion;
  }

  private static String toString(List<RuleInterval> list) {
    StringBuilder sb = new StringBuilder();
    for (RuleInterval ri : list) {
      sb.append('[').append(ri.getStart()).append(',').append(ri.getEnd()).append(')');
    }
    return sb.toString();
  }

  private static GrammarRules sequitur(SAXRecords recs) throws Exception {
    SAXRule grammar = SequiturFactory.runSequitur(recs.getSAXString(" "));
    GrammarRules rules = grammar.toGrammarRulesData();
    SequiturFactory.updateRuleIntervals(rules, recs, true, new double[N], W, 1);
    return rules;
  }

  private static GrammarRules repair(SAXRecords recs) {
    RePairGrammar grammar = RePairFactory.buildGrammar(recs);
    grammar.expandRules();
    grammar.buildIntervals(recs, new double[N], W);
    return grammar.toGrammarRulesData();
  }

  /**
   * The audit's worked example: n 20, w 4, EXACT keeps words at [0, 3, 5, 9, 12] = 'a b a b c'.
   * The 'b' at 3 stands for windows 3 and 4, so the first 'a b' ends after point 7; the 'b' at 9
   * stands for windows 9 to 11, so the second ends after point 14.
   */
  @Test
  public void testWorkedExample() throws Exception {
    SAXRecords recs = records(new int[] { 0, 3, 5, 9, 12 },
        new String[] { "a", "b", "a", "b", "c" });
    assertEquals("[0,8)[5,15)", intervals(sequitur(recs), "a b"));
    assertEquals("[0,8)[5,15)", intervals(repair(recs), "a b"));
  }

  /**
   * An occurrence that ends with the last word covers windows up to n - w and so ends at n.
   */
  @Test
  public void testSeriesTail() throws Exception {
    SAXRecords recs = records(new int[] { 0, 3, 5, 9, 12, 14 },
        new String[] { "a", "b", "c", "a", "b", "c" });
    assertEquals("[0,12)[9,20)", intervals(sequitur(recs), "a b c"));
    assertEquals("[0,12)[9,20)", intervals(repair(recs), "a b c"));

    SAXRule grammar = SequiturFactory.runSequitur(recs.getSAXString(" "));
    GrammarRules rules = grammar.toGrammarRulesData();
    int ruleIdx = -1;
    for (GrammarRuleRecord r : rules) {
      if ("a b c".equals(r.getExpandedRuleString().trim())) {
        ruleIdx = r.getRuleNumber();
      }
    }
    assertEquals("[0,12)[9,20)", toString(SequiturFactory.getRulePositionsByRuleNum(ruleIdx,
        grammar, recs, new double[N], W)));
  }

}
