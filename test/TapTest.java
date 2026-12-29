import dev.dtap.power.TapDetector;

public class TapTest {
    static int n;
    static void check(String name, boolean want, long[][] ev) {
        TapDetector d = new TapDetector(1);
        boolean got = false;
        for (long[] e : ev) got |= d.onEvent((int) e[0], e[1], e[2], e[3]);
        if (got != want) throw new AssertionError(name + ": got " + got);
        n++;
    }
    public static void main(String[] a) {
        check("double tap", true, new long[][]{{0,50,50,1000},{1,51,50,1060},{0,55,52,1200},{1,55,52,1260}});
        check("single tap", false, new long[][]{{0,50,50,1000},{1,50,50,1060}});
        check("too slow", false, new long[][]{{0,50,50,1000},{1,50,50,1060},{0,50,50,1500},{1,50,50,1560}});
        check("far apart", false, new long[][]{{0,50,50,1000},{1,50,50,1060},{0,300,50,1200},{1,300,50,1260}});
        check("tap then swipe down", false, new long[][]{{0,50,50,1000},{1,50,50,1060},{0,50,50,1200},{2,50,200,1230},{1,50,200,1260}});
        check("long press second", false, new long[][]{{0,50,50,1000},{1,50,50,1060},{0,50,50,1200},{1,50,50,1700}});
        check("two fingers", false, new long[][]{{0,50,50,1000},{5,50,50,1010},{6,50,50,1040},{1,50,50,1060},{0,50,50,1200},{1,50,50,1260}});
        check("cancelled", false, new long[][]{{0,50,50,1000},{3,50,50,1060},{0,50,50,1200},{1,50,50,1260}});
        check("three taps after a miss", true, new long[][]{{0,300,50,800},{1,300,50,850},{0,50,50,1000},{1,50,50,1060},{0,50,50,1200},{1,50,50,1260}});
        System.out.println(n + " tap tests passed");
    }
}
