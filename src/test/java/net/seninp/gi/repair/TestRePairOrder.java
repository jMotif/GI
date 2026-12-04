package net.seninp.gi.repair;

import static org.junit.Assert.assertEquals;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;

/**
 * RePair's order rules, shared with saxpy and jmotif-R: among digrams tied at the highest
 * frequency, the one whose leftmost occurrence in the current string comes first becomes the next
 * rule (GI-24, jMotif/GI#33), and a digram's occurrences are substituted left to right (GI-26).
 */
public class TestRePairOrder {

  /**
   * jmotif-conformance rra_rw300_seed152_exact_tail: numpy default_rng(152).standard_normal(300)
   * .cumsum() (datasets/rw300_seed152.csv), SAX via jmotif-sax 2.0.3 ts2saxViaWindow with window 30,
   * PAA 4, alphabet 4, EXACT, threshold 0.01; 111 tokens.
   */
  private static final String SEED152 = "dcab ccab ccbb ccba ccca dcca dcba ddba ddaa dcba dbba dcba"
      + " dcaa ddab dcab dcac dbac daac dabc dacb cbcb cbda ccda cdda cdca cdba ddaa dcba dbba dcba"
      + " dcaa dcab dbab dbbb dabb dacc cacc bbcc abcd accd abcd abbd aacd abcd aacd abcd abdd acdc"
      + " abdc acdc accb bccb bdca ccba dcbb dcab dcac dbac dbbc dabc cabc cacd bacd abcd aadd abdd"
      + " abcd accd abcd accd abcd aacd abcd abdc acdb accb bdcb bdca cdca cdba dcba dcaa dcba dbba"
      + " dbbb dbac cbad bbad bbbd babd bacd aacd abcd accd acdc abdb acdc accc bccb bdbb bdba ccca"
      + " dcba dbbb dbab dcac ccac bbbd bacd cacc cadb";

  private static GrammarRuleRecord rule(GrammarRules rules, int id) {
    return rules.get(id);
  }

  private static String expansion(GrammarRules rules, int id) {
    return rule(rules, id).getExpandedRuleString().trim();
  }

  private static List<Integer> occurrences(GrammarRules rules, int id) {
    return rule(rules, id).getOccurrences();
  }

  private static GrammarRules parse(String s) {
    return NewRepair.parse(s).toGrammarRulesData();
  }

  @Test
  public void testOddRunSubstitutesLeftToRight() {
    GrammarRules rules = parse("a a a");
    assertEquals("R1 a", rules.get(0).getRuleString().trim());
    assertEquals("a a", expansion(rules, 1));
    assertEquals(Arrays.asList(0), occurrences(rules, 1));

    rules = parse("a a a a a");
    assertEquals("R1 R1 a", rules.get(0).getRuleString().trim());
    assertEquals(Arrays.asList(0, 2), occurrences(rules, 1));
  }

  @Test
  public void testTieTakesLeftmostOccurrence() {
    // 'a b' (first at 0) and 'b c' (first at 1) tie at frequency 2
    GrammarRules rules = parse("a b c a b c");
    assertEquals("a b", expansion(rules, 1));
    assertEquals(Arrays.asList(0, 3), occurrences(rules, 1));
    assertEquals("a b c", expansion(rules, 2));
    assertEquals(Arrays.asList(0, 3), occurrences(rules, 2));

    // once 'a a' is taken, 'x b' (first at 5) and 'b c' (first at 6) tie at frequency 3
    rules = parse("a a a a a x b c x b c x b c");
    assertEquals("a a", expansion(rules, 1));
    assertEquals(Arrays.asList(0, 2), occurrences(rules, 1));
    assertEquals("x b", expansion(rules, 2));
    assertEquals(Arrays.asList(5, 8, 11), occurrences(rules, 2));
  }

  @Test
  public void testPaperExampleTies() {
    // four digrams tie at frequency 2; 'abc abc' occurs first
    GrammarRules rules = parse("abc abc cba cba bac xxx abc abc cba cba bac");
    assertEquals("R4 xxx R4", rules.get(0).getRuleString().trim());
    assertEquals("abc abc", expansion(rules, 1));
    assertEquals(Arrays.asList(0, 6), occurrences(rules, 1));
    assertEquals("abc abc cba cba bac", expansion(rules, 4));
    assertEquals(Arrays.asList(0, 6), occurrences(rules, 4));
  }

  /**
   * A substitution moves the leftmost occurrence of digrams already in the queue; ties must use the
   * moved one. If the queue kept the stale position, 'a a' would become R3 and 'b b a b b a' R4.
   * The grammar equals saxpy#30 (c09a486).
   */
  @Test
  public void testTieUsesUpdatedLeftmostOccurrence() {
    GrammarRules rules = parse("b b a a b b a b b a b b a b a a a a");
    assertEquals("R2 a R3 R2 R1 R4 a", rules.get(0).getRuleString().trim());
    assertEquals(5, rules.size());
    assertEquals("b a", expansion(rules, 1));
    assertEquals(Arrays.asList(1, 5, 8, 11, 13), occurrences(rules, 1));
    assertEquals("b b a", expansion(rules, 2));
    assertEquals(Arrays.asList(0, 4, 7, 10), occurrences(rules, 2));
    assertEquals("b b a b b a", expansion(rules, 3));
    assertEquals(Arrays.asList(4), occurrences(rules, 3));
    assertEquals("a a", expansion(rules, 4));
    assertEquals(Arrays.asList(15), occurrences(rules, 4));
  }

  @Test
  public void testSeed152TieTakesFirstOccurrence() {
    // 'abcd accd' (first at 38) and 'aacd abcd' (first at 42) tie at frequency 4 and overlap at
    // token 92; 'abcd accd' becomes R1, as in saxpy and jmotif-R
    GrammarRules rules = parse(SEED152);
    assertEquals(111, SEED152.split(" ").length);
    assertEquals("abcd accd", expansion(rules, 1));
    assertEquals(Arrays.asList(38, 66, 68, 92), occurrences(rules, 1));
    int found = 0;
    for (GrammarRuleRecord r : rules) {
      if ("aacd abcd".equals(r.getExpandedRuleString().trim())) {
        assertEquals(Arrays.asList(42, 44, 71), r.getOccurrences());
        found++;
      }
    }
    assertEquals(1, found);
  }

}
