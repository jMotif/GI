package net.seninp.gi.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import org.junit.Test;
import net.seninp.gi.repair.NewRepair;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SequiturFactory;

/**
 * The Sequitur and RePair string entry points reject a token that contains R, is an integer of
 * 100000 or more, or contains $ or \ (ruling 69, GI-A2-08), before any inference. Before the
 * check, 'a b a b R1 R1' expanded to 'a b a b a b a b', '100001 100001 100001 100001' expanded to
 * '100001 100001' in Sequitur, 'R1 x R1 x' overflowed Sequitur's stack and 'a$1 b a$1 b' threw
 * IndexOutOfBoundsException in RePair.
 */
public class TestTokenGuard {

  private static final String[][] BAD = { { "a b a b R1 R1", "R1", "4", "contains R" },
      { "R x R x", "R", "0", "contains R" },
      // R after the first character (ruling 74): 'aR' and 'aRb' threw NumberFormatException in
      // both expansions, and 'xR1' expanded to 'xa b' where R1 = 'a b'
      { "aR b aR b", "aR", "0", "contains R" }, { "a zR b", "zR", "1", "contains R" },
      { "a b aRb", "aRb", "2", "contains R" }, { "x a b a b xR1 y xR1 y", "xR1", "5", "contains R" },
      { "100001 100001 100001 100001", "100001", "0", "is an integer of 100000 or more" },
      { "a 100000 b", "100000", "1", "is an integer of 100000 or more" },
      { "a b 0100001", "0100001", "2", "is an integer of 100000 or more" },
      { "a +999999999999 b", "+999999999999", "1", "is an integer of 100000 or more" },
      { "a$1 b a$1 b", "a$1", "0", "contains $ or \\" },
      { "a b\\1 a", "b\\1", "1", "contains $ or \\" } };

  /** Tokens near the boundaries that must pass, and SAX words. */
  private static final String GOOD = "a b 99999 099999 -100001 1e6 r1 r ar abc tqs";

  private interface Entry {
    void run(String input) throws Exception;
  }

  private static final String[] NAMES = { "runSequitur", "RePairFactory.buildGrammar(String)",
      "NewRepair.parse" };

  private static final Entry[] ENTRIES = { s -> SequiturFactory.runSequitur(s),
      s -> RePairFactory.buildGrammar(s), s -> NewRepair.parse(s) };

  @Test
  public void rejectsReservedTokens() throws Exception {
    for (int e = 0; e < ENTRIES.length; e++) {
      for (String[] c : BAD) {
        try {
          ENTRIES[e].run(c[0]);
          fail(NAMES[e] + " accepted '" + c[0] + "'");
        }
        catch (IllegalArgumentException ex) {
          assertEquals(NAMES[e] + " '" + c[0] + "'",
              "token '" + c[1] + "' at position " + c[2] + " " + c[3]
                  + ": Sequitur and RePair reserve such tokens for rule names",
              ex.getMessage());
        }
      }
    }
  }

  @Test
  public void acceptsOtherTokens() throws Exception {
    GIUtils.checkTokens(GOOD);
    // the SAX alphabet, a to t
    for (char c = 'a'; c <= 't'; c++) {
      GIUtils.checkTokens(c + " " + c + c + " " + c + "a" + c);
    }
    GIUtils.checkTokens(null);
    GIUtils.checkTokens("");
    String input = "a b 99999 a b 99999 c";
    assertEquals(input,
        SequiturFactory.runSequitur(input).toGrammarRulesData().get(0).getExpandedRuleString()
            .trim());
    RePairGrammar g = RePairFactory.buildGrammar(input);
    g.expandRules();
    assertEquals(input, g.toGrammarRulesData().get(0).getExpandedRuleString().trim());
  }
}
