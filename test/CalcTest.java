import com.salaryhike.calculator.HikeCalculator;

/** Plain-JVM harness for the calculator maths. Run it with ./test.sh. */
public class CalcTest {

    private static int failures = 0;

    private static void check(String what, String actual, String expected) {
        boolean ok = actual.equals(expected);
        if (!ok) {
            failures++;
        }
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + what
                + "  ->  " + actual + (ok ? "" : "   (expected " + expected + ")"));
    }

    public static void main(String[] args) {
        System.out.println("=== Worked example: 25,000 -> 31,000 take-home on a 3,40,000 CTC ===");
        HikeCalculator r = new HikeCalculator(25000, 31000, 340000);
        check("Monthly Increment", HikeCalculator.inr(r.monthlyIncrement), "₹6,000");
        check("Take-Home Hike   ", HikeCalculator.pct(r.takeHomeHikePct), "24.00%");
        check("New CTC          ", HikeCalculator.inr(r.newCtc), "₹4,24,000");
        check("CTC Hike         ", HikeCalculator.pct(r.ctcHikePct), "24.71%");
        System.out.println("\n" + r.basis() + "\n");

        System.out.println("=== The simpler model the app deliberately does NOT use ===");
        double naive = 340000 * (1 + (31000 - 25000) / 25000.0);
        System.out.println("  Prev CTC x (1 + take-home hike%) = "
                + HikeCalculator.inr(naive) + "   <-- rejected");
        System.out.println("  Difference from the gross-up     = "
                + HikeCalculator.inr(424000 - naive) + "\n");
        check("Naive model is lower", HikeCalculator.inr(424000 - naive), "₹2,400");

        System.out.println("=== Indian digit grouping ===");
        check("100            ", HikeCalculator.inr(100), "₹100");
        check("1000           ", HikeCalculator.inr(1000), "₹1,000");
        check("25000          ", HikeCalculator.inr(25000), "₹25,000");
        check("340000         ", HikeCalculator.inr(340000), "₹3,40,000");
        check("1234567        ", HikeCalculator.inr(1234567), "₹12,34,567");
        check("123456789      ", HikeCalculator.inr(123456789), "₹12,34,56,789");
        check("4837.50        ", HikeCalculator.inr(4837.5), "₹4,837.50");
        check("-1234          ", HikeCalculator.inr(-1234), "-₹1,234");
        check("0              ", HikeCalculator.inr(0), "₹0");

        System.out.println("\n=== Edge cases ===");
        HikeCalculator flat = new HikeCalculator(20000, 20000, 300000);
        check("No change: increment", HikeCalculator.inr(flat.monthlyIncrement), "₹0");
        check("No change: new CTC  ", HikeCalculator.inr(flat.newCtc), "₹3,00,000");
        check("No change: CTC hike ", HikeCalculator.pct(flat.ctcHikePct), "0.00%");

        HikeCalculator cut = new HikeCalculator(30000, 27000, 450000);
        check("Pay cut: increment  ", HikeCalculator.inr(cut.monthlyIncrement), "-₹3,000");
        check("Pay cut: hike       ", HikeCalculator.pct(cut.takeHomeHikePct), "-10.00%");
        check("Pay cut: new CTC    ", HikeCalculator.inr(cut.newCtc), "₹4,08,000");

        HikeCalculator big = new HikeCalculator(150000, 210000, 2400000);
        check("Senior: increment   ", HikeCalculator.inr(big.monthlyIncrement), "₹60,000");
        check("Senior: hike        ", HikeCalculator.pct(big.takeHomeHikePct), "40.00%");
        check("Senior: new CTC     ", HikeCalculator.inr(big.newCtc), "₹32,41,000");

        // 72,000 a year of increment with no employer loading is exactly 72,000 of CTC.
        HikeCalculator noLoading = new HikeCalculator(25000, 31000, 340000, 0d);
        check("0% loading: new CTC ", HikeCalculator.inr(noLoading.newCtc), "₹4,12,000");

        System.out.println("\n=== Guard rails ===");
        expectThrow("prevTakeHome = 0", 0, 31000, 340000);
        expectThrow("prevTakeHome < 0", -100, 31000, 340000);
        expectThrow("prevCtc = 0", 25000, 31000, 0);

        System.out.println(failures == 0
                ? "\nALL CHECKS PASSED"
                : "\n" + failures + " CHECK(S) FAILED");
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void expectThrow(String what, double a, double b, double c) {
        try {
            new HikeCalculator(a, b, c);
            failures++;
            System.out.println("  FAIL  " + what + "  ->  no exception thrown");
        } catch (IllegalArgumentException ex) {
            System.out.println("  PASS  " + what + "  ->  rejected: " + ex.getMessage());
        }
    }
}
