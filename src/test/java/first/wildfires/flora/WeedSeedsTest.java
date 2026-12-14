package first.wildfires.flora;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static first.wildfires.flora.WeedSeeds.Rules.*;

public final class WeedSeedsTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        check("tfc:grass/loam".equals(target("tfc:dirt/loam")));
        for (String kind : List.of("duff", "clay_duff")) {
            for (String soil : List.of("loam", "silt", "silty_loam", "sandy_loam", "fluvisol", "mollisol", "oxisol", "podzol")) {
                String duff = "tfe:" + kind + "/" + soil;
                check(duff.equals(target(duff)) && vegetationGround(duff));
                check(wormChance(duff) == 30 && !SOILS.containsKey(duff));
            }
        }
        check("tfc:duff/loam".equals(target("tfc:duff/loam")));
        check(vegetationGround("tfc:grass/loam") && !vegetationGround("tfc:dirt/loam"));
        check(!vegetationGround("minecraft:stone"));
        check("tfc:clay_grass/silt".equals(target("tfc:clay/silt")));
        check(target("kubejs:weed_seeds") == null && target("minecraft:stone") == null);
        for (String g : GRASS) check(g.equals(target(g)));
        check(wormChance("tfe:duff/loam") == 30 && wormChance("tfc:grass/loam") == 15);
        Map<String,Integer> pending = new HashMap<>();
        queue(pending, "p", "tfc:dirt/loam");
        queue(pending, "p", "tfc:dirt/loam");
        queue(pending, "q", "minecraft:stone");
        check(pending.size() == 1 && pending.get("p") == 15);

        check(patchAttempts(false) == 24 && patchLimit(false) == 12);
        check(patchAttempts(true) == 8 && patchLimit(true) == 3);
        int flowerSteps = 0;
        for (int i = 0; i < patchAttempts(true); i++) flowerSteps += walkLength(i);
        check(flowerSteps == 10);
        check(rollFlower(n -> { check(n == 10); return 0; }));
        for (int i = 1; i < 10; i++) {
            int roll = i;
            check(!rollFlower(n -> roll));
        }
        check(rollTallFlower(n -> { check(n == 3); return 0; }));
        check(!rollTallFlower(n -> 1) && !rollTallFlower(n -> 2));
        check(flowerCount(n -> 0) == 1 && flowerCount(n -> 1) == 2 && flowerCount(n -> 2) == 3);
        check("tall".equals(chooseFlower(List.of("tall"), List.of("short"), true, v -> true, n -> 0)));
        check("short".equals(chooseFlower(List.of("tall"), List.of("short"), false, v -> true, n -> 0)));
        check("short".equals(chooseFlower(List.of("tall"), List.of("short"), true, "short"::equals, n -> 0)));
        check(chooseFlower(List.of("tall"), List.of("short"), false, v -> false, n -> 0) == null);
        check(walkLength(0) == 1 && walkLength(PATCH_ATTEMPTS - 1) == 4);
        int totalSteps = 0;
        for (int i = 0; i < PATCH_ATTEMPTS; i++) totalSteps += walkLength(i);
        check(totalSteps == 60);

        List<String> candidates = List.of("first", "second", "wrongClimate");
        Random random = new Random(42);
        int count = 0;
        for (int i = 0; i < 10000; i++) {
            String choice = choose(candidates, v -> !v.equals("wrongClimate"), random::nextInt);
            check(choice.equals("first") || choice.equals("second"));
            if (choice.equals("first")) count++;
        }
        check(count > 4700 && count < 5300);
        check(choose(candidates, v -> false, random::nextInt) == null);
        check("second".equals(choose(candidates, "second"::equals, random::nextInt)));
        int flowers = 0, tallFlowers = 0;
        for (int i = 0; i < 100000; i++) {
            if (!rollFlower(random::nextInt)) continue;
            flowers++;
            if (rollTallFlower(random::nextInt)) tallFlowers++;
        }
        check(flowers > 9600 && flowers < 10400);
        check(tallFlowers * 100 > flowers * 31 && tallFlowers * 100 < flowers * 36);
        System.out.println("PASS duff, soil, drop dedup, plant selection/limits and flower odds: " + flowers
            + "/100000 flower rolls, " + tallFlowers + "/" + flowers + " tall rolls");
    }
}
