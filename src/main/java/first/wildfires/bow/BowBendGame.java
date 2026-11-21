package first.wildfires.bow;

/**
 * 压弯小游戏的数据模型（服务端与客户端共用）。
 *
 * <h2>游戏规则（老大 2026-11-17 定）</h2>
 *
 * <p>黄区、绿区和低温黑区以中点对称。400 °C 及以上时使用正常区域：
 * 浸过水的弓臂绿区占 10%、黄区占 20%；干弓臂绿区占 5%、黄区占 10%。
 * 低温时黑区会占据中间的大部分轨道，命中黑区会让弓臂断裂。
 *
 * <h2>三次压弯</h2>
 *
 * <p>每次指针速度逐渐加快（见 {@link #speedForRound(int)}）。
 * 每次命中记 1 分（红）/ 2 分（黄）/ 3 分（绿），黑区直接断裂；三次满分 9 分，
 * 直接作为 {@code BowBendLevel}（0~9）存进物品。
 *
 * <h2>温度</h2>
 *
 * <p>整个小游戏期间温度按 {@link BowArmHeat#COOLING_PER_SECOND} 下降。任意温度都能开始；
 * 0 °C 时只有 5% 黄区、80% 黑区和 15% 红区，200 °C 时黑区消失，
 * 400 °C 时恢复正常区域。
 */
public final class BowBendGame {

    /** 一次判定落在哪个区。 */
    public enum Zone {
        /** 红区：能压弯，但品质差。 */
        RED(1),
        /** 黄区：中等。 */
        YELLOW(2),
        /** 绿区：完美。 */
        GREEN(3),
        /** 黑区：木料在低温下受力断裂。 */
        BLACK(0);

        private final int score;

        Zone(int score) {
            this.score = score;
        }

        public int score() {
            return score;
        }
    }

    /** 每轮指针的基础速度（条/秒）。第 1 轮。 */
    private static final double BASE_SPEED = 0.9D;

    /** 每轮加速度：每多一轮就乘这个系数。 */
    private static final double SPEED_ACCEL = 1.35D;

    /** 0 °C 时黄区总宽度。 */
    private static final double COLD_YELLOW_WIDTH = 0.05D;

    /** 0 °C 时黑区总宽度。 */
    private static final double COLD_BLACK_WIDTH = 0.80D;

    /** 黑区随温度消失的温度。 */
    public static final double BLACK_END_TEMPERATURE = 200.0D;

    /** 绿区恢复到正常宽度的温度。 */
    public static final double NORMAL_ZONE_TEMPERATURE = 400.0D;

    private BowBendGame() {
    }

    /**
     * 第 {@code round} 轮的指针速度（条/秒）。
     *
     * @param round 从 1 开始
     */
    public static double speedForRound(int round) {
        return BASE_SPEED * Math.pow(SPEED_ACCEL, Math.max(0, round - 1));
    }

    /**
     * 按 HUD 上同样的边界，判断条上的位置落在哪个区。
     *
     * @param pos  0.0 ~ 1.0
     * @param dry  true = 没浸水（干木），黄绿区更窄
     */
    public static Zone zoneAt(double pos, boolean dry) {
        return zoneAt(pos, dry, NORMAL_ZONE_TEMPERATURE);
    }

    /**
     * 按当前位置、木料状态和当前温度判断命中区域。
     *
     * <p>轨道从外到内依次为：红、黑、黄、绿、黄、黑、红。这样黑区收窄时，
     * 黄色和绿色仍保持在轨道中间，视觉上和正常的弧形判定条一致。
     */
    public static Zone zoneAt(double pos, boolean dry, double temperature) {
        double clampedPos = Math.max(0.0D, Math.min(1.0D, pos));
        double distanceFromCenter = Math.abs(clampedPos - 0.5D);
        double greenHalf = greenWidthAt(dry, temperature) / 2.0D;
        double yellowHalf = yellowWidthAt(dry, temperature) / 2.0D;
        double blackHalf = blackWidthAt(temperature) / 2.0D;

        if (greenHalf > 0.0D && distanceFromCenter <= greenHalf) {
            return Zone.GREEN;
        }
        if (distanceFromCenter <= greenHalf + yellowHalf) {
            return Zone.YELLOW;
        }
        if (blackHalf > 0.0D && distanceFromCenter <= greenHalf + yellowHalf + blackHalf) {
            return Zone.BLACK;
        }
        return Zone.RED;
    }

    /** 绿区总宽度（居中，两侧各一半）。 */
    public static double greenWidth(boolean dry) {
        return dry ? 0.05D : 0.10D;
    }

    /** 温度对应的绿区总宽度。 */
    public static double greenWidthAt(boolean dry, double temperature) {
        double progress = clamp01((temperature - BLACK_END_TEMPERATURE)
            / (NORMAL_ZONE_TEMPERATURE - BLACK_END_TEMPERATURE));
        return greenWidth(dry) * progress;
    }

    /** 黄区总宽度（在绿区两侧，各一半）。 */
    public static double yellowWidth(boolean dry) {
        return dry ? 0.10D : 0.20D;
    }

    /** 温度对应的黄区总宽度。0~200 °C 保持 5%，之后回到正常宽度。 */
    public static double yellowWidthAt(boolean dry, double temperature) {
        double progress = clamp01((temperature - BLACK_END_TEMPERATURE)
            / (NORMAL_ZONE_TEMPERATURE - BLACK_END_TEMPERATURE));
        return COLD_YELLOW_WIDTH + (yellowWidth(dry) - COLD_YELLOW_WIDTH) * progress;
    }

    /** 温度对应的黑区总宽度。0 °C 为 80%，200 °C 消失。 */
    public static double blackWidthAt(double temperature) {
        return COLD_BLACK_WIDTH * (1.0D - clamp01(temperature / BLACK_END_TEMPERATURE));
    }

    /** 红区总宽度，始终填满轨道剩余空间。 */
    public static double redWidthAt(boolean dry, double temperature) {
        return Math.max(0.0D, 1.0D - greenWidthAt(dry, temperature)
            - yellowWidthAt(dry, temperature) - blackWidthAt(temperature));
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    /**
     * 指针在条上来回跑的位置。
     *
     * @param ticks  已经过的 tick 数
     * @param round  第几轮（决定速度）
     * @return 0.0 ~ 1.0 的位置
     */
    public static double pointerPosition(int ticks, int round) {
        double seconds = ticks / 20.0D;
        double travel = seconds * speedForRound(round);
        // 三角形波：0→1→0 循环
        double phase = travel % 2.0D;
        return phase <= 1.0D ? phase : 2.0D - phase;
    }

    /**
     * 带小数 tick 的指针位置 —— <b>这是指针顺滑的关键</b>。
     *
     * <h2>为什么原来的指针「太钝」</h2>
     *
     * <p>原来 HUD 里用的是 {@code pointerPosition(整数tick, round)}：
     * tick 每秒只变 20 次，而屏幕每秒刷 60 帧以上 ⇒ <b>指针每 3 帧才动一格</b>，
     * 看起来就是一顿一顿的。
     *
     * <p>修法：把 {@code partialTick}（0~1 的帧内插值系数）也算进去，
     * 时间轴变成连续的小数，指针就能每帧移动 —— 这才是真正的「丝滑」。
     *
     * @param ticks       已经过的 tick 数
     * @param partialTick 当前帧的插值系数（0~1）
     * @param round       第几轮
     */
    public static double pointerPositionSmooth(int ticks, float partialTick, int round) {
        double seconds = (ticks + partialTick) / 20.0D;
        double travel = seconds * speedForRound(round);
        double phase = travel % 2.0D;
        return phase <= 1.0D ? phase : 2.0D - phase;
    }

    /** 三次满分。 */
    public static final int MAX_SCORE = 9;

}
