package dev.wut.os;

import java.util.*;

public final class HomeModelTest {
    public static void main(String[] args) {
        List<String> ids = Arrays.asList("a/1", "b/1", "b/2", "c/1", "d/1");
        assert HomeModel.resolve(null, ids, 4).equals(ids.subList(0, 4));
        assert HomeModel.resolve("", ids, 4).isEmpty();
        assert HomeModel.resolve("b/1,x,c/1,b/1,b/2", ids, 4).equals(Arrays.asList("b/1","c/1","b/2"));
        assert HomeModel.resolve("a/1,b/1", ids, 1).equals(Collections.singletonList("a/1"));
        assert HomeModel.matches("ข้อความ", "com.example", "ความ");
        assert HomeModel.matches("MUSIC", "com.media", "  music  ");
        assert HomeModel.matches("Mail", "com.android.email", "ANDROID");
        assert !HomeModel.matches("Mail", "com.android.email", "ABC");
        assert HomeModel.columns(320, 1f) == 4;
        assert HomeModel.columns(320, 2f) == 2;
        assert HomeModel.columns(2000, 1f) == 9;
        // The four Home shortcuts wrap in pairs when the padded width cannot fit four labels.
        assert HomeModel.columns(360 - 36, 1f) >= 4;
        assert HomeModel.columns(360 - 36, 2f) < 4;
        assert HomeModel.columns(540, 1.5f) >= 4;
        assert HomeModel.swipe(10, 60, true, false) == HomeModel.Swipe.CONTROLS;
        assert HomeModel.swipe(-20, 90, true, true) == HomeModel.Swipe.CONTROLS;
        assert HomeModel.swipe(0, 59, true, true) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(-50, 100, true, true) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(0, 300, false, true) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(0, 300, false, false) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(69, -91, true, true) == HomeModel.Swipe.DRAWER;
        assert HomeModel.swipe(0, -200, false, true) == HomeModel.Swipe.DRAWER;
        assert HomeModel.swipe(0, -200, true, false) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(0, -90, false, true) == HomeModel.Swipe.NONE;
        assert HomeModel.swipe(70, -91, false, true) == HomeModel.Swipe.NONE;
        HomeModel.History history = new HomeModel.History("a,b,,a,c", new HashSet<>(Arrays.asList("b", "x")));
        assert history.order.equals(Arrays.asList("a", "b", "c"));
        assert history.locked.equals(Collections.singleton("b"));
        history.remember("b");
        assert history.order.equals(Arrays.asList("b", "a", "c"));
        assert !history.remove("b") && history.remove("c");
        history.toggleLock("a");
        history.remember("d");
        history.clearUnlocked();
        assert history.order.equals(Arrays.asList("b", "a"));
        history.toggleLock("a");
        history.clearUnlocked();
        assert history.order.equals(Collections.singletonList("b"));
        for (int i = 0; i < 100; i++) history.remember("app" + i);
        assert history.order.size() == HomeModel.History.LIMIT;
        assert history.order.get(0).equals("app99") && history.order.contains("b");
        assert !history.order.contains("app0");
        for (String id : history.order) if (!history.locked.contains(id)) history.toggleLock(id);
        history.remember("new");
        assert history.order.size() == HomeModel.History.LIMIT && !history.order.contains("new");
        history.retain(Collections.singleton("b"));
        assert history.order.equals(Collections.singletonList("b"));
        assert history.locked.equals(Collections.singleton("b"));
        history.toggleLock("b");
        history.clearUnlocked();
        assert history.order.isEmpty();
        System.out.println("Home model and launch history passed");
    }
}
