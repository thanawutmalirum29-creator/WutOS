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
        System.out.println("Home model passed");
    }
}
