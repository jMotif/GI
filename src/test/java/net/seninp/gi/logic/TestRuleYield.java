package net.seninp.gi.logic;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SequiturFactory;

/**
 * The rule yield is the number of terminals in the expanded rule for Sequitur and RePair alike
 * (GI-28). The expanded strings still differ: Sequitur's end with a space.
 */
public class TestRuleYield {

  private static void assertYields(GrammarRules rules) {
    for (GrammarRuleRecord r : rules) {
      if (r.getRuleNumber() == 0) {
        continue;
      }
      String expanded = r.getExpandedRuleString();
      assertEquals("R" + r.getRuleNumber() + " '" + expanded + "'",
          expanded.trim().split(" ").length, r.getRuleYield());
    }
  }

  @Test
  public void testYieldIsTerminalCount() throws Exception {
    for (String s : new String[] { "a b c a b c", "a b a b a b a b" }) {
      GrammarRules sequitur = SequiturFactory.runSequitur(s).toGrammarRulesData();
      assertYields(sequitur);

      RePairGrammar rg = RePairFactory.buildGrammar(s);
      rg.expandRules();
      GrammarRules repair = rg.toGrammarRulesData();
      assertYields(repair);
    }
  }

  @Test
  public void testSameRuleSameYield() throws Exception {
    GrammarRules sequitur = SequiturFactory.runSequitur("a b c a b c").toGrammarRulesData();
    RePairGrammar rg = RePairFactory.buildGrammar("a b c a b c");
    rg.expandRules();
    GrammarRules repair = rg.toGrammarRulesData();

    GrammarRuleRecord s = null;
    for (GrammarRuleRecord r : sequitur) {
      if ("a b c ".equals(r.getExpandedRuleString())) {
        s = r;
      }
    }
    GrammarRuleRecord p = null;
    for (GrammarRuleRecord r : repair) {
      if ("a b c".equals(r.getExpandedRuleString())) {
        p = r;
      }
    }
    assertEquals(3, s.getRuleYield());
    assertEquals(3, p.getRuleYield());
  }

}
