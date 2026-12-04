package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.TreeSet;
import org.junit.Test;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;

/**
 * Greedy pruning stops when no rule covers a new point (GI-6). It used to take a zero-gain rule
 * whenever some point stayed uncovered, and such a rule could push other rules out of the cover.
 */
public class TestRulePruningZeroGain {

  private static GrammarRuleRecord rule(int id, String str, int start, int end) {
    GrammarRuleRecord r = new GrammarRuleRecord();
    r.setRuleNumber(id);
    r.setRuleString(str);
    r.setExpandedRuleString(str);
    ArrayList<RuleInterval> intervals = new ArrayList<RuleInterval>();
    intervals.add(new RuleInterval(start, end));
    r.setRuleIntervals(intervals);
    r.setOccurrences(new int[] { start });
    return r;
  }

  @Test
  public void testZeroGainRuleIsNotTaken() {
    // series of 20 points; no rule covers points 10..19
    GrammarRules rules = new GrammarRules();
    GrammarRuleRecord r0 = new GrammarRuleRecord();
    r0.setRuleNumber(0);
    r0.setRuleString("R1 R2 R3");
    rules.addRule(r0);
    rules.addRule(rule(1, "a b", 0, 6)); // delta 6 / 4, taken first
    rules.addRule(rule(2, "c d", 5, 10)); // then this one: 4 new points
    // covers [0, 10) but its long expansion makes its delta the smallest; after R1 and R2 it adds
    // nothing, and taking it would make R1 and R2 redundant
    rules.addRule(rule(3, "a b c d e f g h i j k l", 0, 10));

    GrammarRules pruned = RulePrunerFactory.performPruning(new double[20], rules);

    TreeSet<Integer> ids = new TreeSet<Integer>();
    for (GrammarRuleRecord r : pruned) {
      ids.add(r.getRuleNumber());
    }
    assertEquals("[0, 1, 2]", ids.toString());
  }

}
