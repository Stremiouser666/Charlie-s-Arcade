package com.zeus.browser.arcade;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.HashMap;

/** Lightweight, self-contained pixel-art cat-versus-dogs arcade game. */
public class ArcadeView extends View {
    // ---- screen / game modes ----
    private static final int MODE_TITLE = 0;
    private static final int MODE_DIFFICULTY = 1;
    private static final int MODE_PLAYING = 2;
    private static final int MODE_NAME_ENTRY = 3;
    private static final int MODE_GAME_OVER = 4;
    private static final int MODE_ALL_LIVES_LOST = 5;

    private static final int TRANSITION_NONE = 0;
    private static final int TRANSITION_WAVE_INTRO = 1;
    private static final int TRANSITION_SHIP_EXIT = 2;
    private static final int TRANSITION_WAVE_CLEAR_PAUSE = 3;
    private static final int TRANSITION_POST_SHIP_PAUSE = 4;
    private static final long BOSS_VICTORY_MS = 2700L;
    private static final long BOSS_SCORE_COUNT_MS = 2000L;
    private static final long BOSS_ENTRY_MS = 620L;
    private static final long WAVE_TITLE_MS = 1500L;
    private static final long WAVE_COUNTDOWN_GAP_MS = 750L;
    private static final long COUNTDOWN_NUMBER_MS = 1000L;
    private static final long GO_DISPLAY_MS = 500L;
    private static final long WAVE_CLEAR_PAUSE_MS = 500L;
    private static final long SHIP_EXIT_MS = 1333L;
    private static final long POST_SHIP_PAUSE_MS = 500L;

    public interface GameEvents {
        void onFinalVideoRequested();
    }

    // ---- difficulty levels ----
    private static final int DIFF_EASY = 0;
    private static final int DIFF_MEDIUM = 1;
    private static final int DIFF_HARD = 2;
    private static final String[] DIFF_LABELS = {"Easy", "Medium", "Hard"};
    private static final String[] DIFF_UPPER = {"EASY", "MEDIUM", "HARD"};
    private static final String[] DIFF_DESCS = {
            "RELAXED DOGS  -  GENTLE PACE",
            "STANDARD SPEED  -  BALANCED PACE",
            "FASTER DOGS  -  BRISK PACE"
    };

    // ---- enemy movement patterns (Wave 4+) ----
    private static final int MOVE_CLASSIC = 0;
    private static final int MOVE_ALTERNATING_ROWS = 1;
    private static final int MOVE_SINE_WEAVE = 2;
    private static final int MOVE_ACCORDION = 3;
    private static final int MOVE_DIVE_BOMBERS = 4;
    private static final int MOVE_SWARM = 5;
    private static final int MOVE_PINCER = 6;
    private static final int MOVE_SPIRAL = 7;
    private static final int MOVE_FORMATION_BREAK = 8;
    private static final int MOVE_ZIGZAG = 9;
    private static final int MOVE_SPIRAL_DIVERS = 10;

    private static final int POWER_MISSILES = 0, POWER_TRIPLE = 1, POWER_PAW_BOMB = 2,
            POWER_FREEZE = 3, POWER_MAGNET = 4, POWER_GOLD_SHIELD = 5,
            POWER_LIGHTNING = 6, POWER_MEGA_LASER = 7, POWER_SCORE_FRENZY = 8,
            POWER_GOLDEN_FISH = 9, POWER_INFERNO = 10;

    // ---- Alpha Hound Boss variants ----
    private static final int BOSS_ROTTWEILER = 0; // Boss #1: Spiked Rottweiler Warlord
    private static final long ROTTWEILER_SLAM_CYCLE_MS = 4300L;
    private static final long ROTTWEILER_SLAM_IMPACT_AT = 1450L;
    private static final int BOSS_BULLDOG = 1;    // Boss #2: Armored Mech-Bulldog
    private static final int BOSS_DOBERMAN = 2;   // Boss #3: Cyber-Doberman Dreadnought

    // Ordinary-wave specialist enemies.
    private static final int SPECIAL_NONE = 0;
    private static final int SPECIAL_GRAVITY = 1;
    private static final int SPECIAL_PHANTOM = 2;
    private static final int GRAVITY_PHANTOM_WAVE = 5;
    private static final long GRAVITY_STUN_MS = 260L;
    private static final long PHANTOM_RISE_MS = 1050L;
    private static final long PHANTOM_DISSOLVE_MS = 520L;
    private static final long PHANTOM_CYCLE_MS = 4000L;

    // ---- effect timings (ms) ----
    private static final long DOG_BLAST_MS = 380, CHARLIE_BLAST_MS = 950,
            MEGA_BLAST_MS = 680,
            CHARLIE_HIT_MS = 1500,      // Charlie cannot lose another life during this time
            CHARLIE_HIDE_MS = 500,      // Charlie is hidden inside the blast for this long
            GAME_OVER_ANIM_MS = 1100,   // length of the GAME OVER dramatic zoom-in
            GAME_OVER_LOCK_MS = 2400,   // cooldown before returning from game over
            ALL_LIVES_LOST_MS = 1900,   // pixelated zoom-in + beat before Top-10 / Game Over
            NAME_ENTRY_LOCK_MS = 450,   // guard against accidental taps as name entry opens
            WAVE_BANNER_MS = 1500,      // wave intro banner duration
            SHAKE_MS = 260,             // screen shake duration
            LB_ZOOM_HOLD_MS = 3000,     // high score zoom-out hold duration on start screen
            LB_ZOOM_TRANS_MS = 420,     // zoom-in / zoom-out transition speed
            SHIELD_DURATION_MS = 15000L,// 15-second shield duration
            OVERCHARGE_DURATION_MS = 12000L, // twin-stream yarn overcharge duration
            GOLDEN_FISH_DURATION_MS = 10000L,
            TRIPLE_PAW_DURATION_MS = 12000L,
            FREEZE_DURATION_MS = 4000L,
            MAGNET_MIN_DURATION_MS = 60000L,
            MAGNET_MAX_DURATION_MS = 90000L,
            REFLECT_DURATION_MS = 8000L,
            SCORE_FRENZY_DURATION_MS = 12000L,
            MEGA_LASER_DURATION_MS = 4000L,
            INFERNO_DURATION_MS = 5000L,
            INFERNO_SHOT_INTERVAL_MS = 95L,
            BOSS_BEAM_CHARGE_MS = 900L,
            BOSS_BEAM_DURATION_MS = 650L,
            HIT_STOP_MS = 90L,          // heavy arcade impact freeze on mega blasts & boss hits
            CHEAT_BANNER_MS = 1600L;    // cheat confirmation flash/banner duration
    private static final int[][] TEST_ITEM_SECTIONS = {
            {0, 2, 4},                         // Points & Lives
            {1},                               // Shields
            {5, 7, 8, 9, 14, 17},               // Weapons
            {3, 6, 10, 11, 12, 13, 15, 16}    // Special Powers
    };
    private static final String[] TEST_ITEM_SECTION_NAMES = {
            "POINTS & LIVES", "SHIELDS", "WEAPONS", "SPECIAL POWERS", "WAVE PATTERN", "CHEATS"
    };
    private static final int[] TEST_WAVE_PATTERN_VALUES = {
            -1, MOVE_CLASSIC, MOVE_ALTERNATING_ROWS, MOVE_SINE_WEAVE, MOVE_ACCORDION,
            MOVE_DIVE_BOMBERS, MOVE_SWARM, MOVE_PINCER, MOVE_SPIRAL,
            MOVE_FORMATION_BREAK, MOVE_ZIGZAG, MOVE_SPIRAL_DIVERS
    };
    private static final String[] TEST_WAVE_PATTERN_NAMES = {
            "RANDOM (NORMAL WAVES)", "CLASSIC", "ALTERNATING ROWS", "SINE WEAVE",
            "ACCORDION", "DIVE BOMBERS", "SWARM", "PINCER", "SPIRAL",
            "FORMATION BREAK", "ZIGZAG", "SPIRAL DIVERS"
    };
    // ---- bounded spiral & accordion formations ----
    private static final float ACCORDION_SPEED = 1.5209f;   // 15% faster, applied three times
    private static final float SPIRAL_SPIN_RATE = 0.65f;    // radians per second, never stops
    private static final float BOUNDED_DROP_PER_MS = 0.00000625f; // 0.025 every 4 seconds, like a classic wave
    private static final float BOUNDED_MAX_DROP = 0.22f;    // lowest rows stop well above the shields
    private static final int GRID_SLOTS = 32;               // 4 rows x 8 columns
    private static final float SPIRAL_RX = 0.36f, SPIRAL_RY = 0.14f, SPIRAL_CY = 0.32f;
    private static final float SPIRAL_GOLDEN_ANGLE = 2.3999632f; // radians, about 137.5 degrees

    private static final float BONE_TOP_Y = 0.135f;  // bonus bone flies across the top of the screen
    private static final float MOUSE_TOP_Y = 0.185f; // bonus mouse flies across upper sky

    // ---- cheat sequences: DOWN is reserved for weapon selection ----
    private static final int[] CHEAT_LIVES_SEQ = {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT
    };
    private static final int[] CHEAT_SHIELD_SEQ = {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_RIGHT
    };
    private static final int[] CHEAT_OVERCHARGE_SEQ = {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP
    };

    // ---- sound (ToneGenerator on a tiny background thread; every failure is ignored) ----
    private static final int MSG_INIT = 1, MSG_TONE = 2, MSG_STOP = 3;
    private static final int PRIO_MARCH = 0, PRIO_FIRE = 1, PRIO_NOTE = 2, PRIO_HIT = 3,
            PRIO_LIFE = 4, PRIO_OVER = 5;
    private static final int TONE_VOLUME = 60; // 0-100
    private static final int[] SND_FIRE = {
            ToneGenerator.TONE_DTMF_3, 26, 28, ToneGenerator.TONE_DTMF_2, 26, 28,
            ToneGenerator.TONE_DTMF_1, 26, 28};
    private static final int[] SND_BOOM = {
            ToneGenerator.TONE_DTMF_P, 35, 35, ToneGenerator.TONE_DTMF_0, 35, 35,
            ToneGenerator.TONE_DTMF_S, 35, 35, ToneGenerator.TONE_DTMF_1, 50, 50};
    private static final int[] SND_MEGA_BOOM = {
            ToneGenerator.TONE_DTMF_P, 60, 65, ToneGenerator.TONE_DTMF_9, 55, 60,
            ToneGenerator.TONE_DTMF_5, 55, 60, ToneGenerator.TONE_DTMF_0, 80, 85};
    private static final int[] SND_ARMOR = {
            ToneGenerator.TONE_DTMF_6, 30, 35, ToneGenerator.TONE_DTMF_9, 30, 35};
    private static final int[] SND_BONE_APPEAR = {
            ToneGenerator.TONE_DTMF_4, 55, 70, ToneGenerator.TONE_DTMF_9, 75, 75};
    private static final int[] SND_BONE_HIT = {
            ToneGenerator.TONE_DTMF_8, 40, 45, ToneGenerator.TONE_DTMF_P, 65, 70};
    private static final int[] SND_BONE = {
            ToneGenerator.TONE_DTMF_1, 55, 65, ToneGenerator.TONE_DTMF_5, 55, 65,
            ToneGenerator.TONE_DTMF_9, 55, 65, ToneGenerator.TONE_DTMF_P, 140, 140};
    private static final int[] SND_SHIELD = {
            ToneGenerator.TONE_DTMF_2, 50, 55, ToneGenerator.TONE_DTMF_6, 50, 55,
            ToneGenerator.TONE_DTMF_A, 75, 80};
    private static final int[] SND_GOLDEN = {
            ToneGenerator.TONE_DTMF_2, 55, 45, ToneGenerator.TONE_DTMF_6, 55, 45,
            ToneGenerator.TONE_DTMF_9, 65, 45, ToneGenerator.TONE_DTMF_P, 170, 160};
    private static final int[] SND_CHEAT = {
            ToneGenerator.TONE_DTMF_1, 45, 50, ToneGenerator.TONE_DTMF_3, 45, 50,
            ToneGenerator.TONE_DTMF_5, 45, 50, ToneGenerator.TONE_DTMF_7, 45, 50,
            ToneGenerator.TONE_DTMF_9, 60, 65, ToneGenerator.TONE_DTMF_P, 150, 150};
    private static final int[] SND_COUNT_2 = {
            ToneGenerator.TONE_DTMF_5, 110, 35};
    private static final int[] SND_GO = {
            ToneGenerator.TONE_DTMF_9, 90, 25, ToneGenerator.TONE_PROP_ACK, 220, 0};
    private static final int[] SND_SCORE_TALLY = {
            ToneGenerator.TONE_DTMF_1, 70, 100, ToneGenerator.TONE_DTMF_2, 70, 100,
            ToneGenerator.TONE_DTMF_3, 70, 100, ToneGenerator.TONE_DTMF_4, 70, 100,
            ToneGenerator.TONE_DTMF_5, 70, 100, ToneGenerator.TONE_DTMF_6, 70, 100,
            ToneGenerator.TONE_DTMF_7, 70, 100, ToneGenerator.TONE_DTMF_8, 70, 100,
            ToneGenerator.TONE_DTMF_9, 70, 100, ToneGenerator.TONE_DTMF_6, 70, 100,
            ToneGenerator.TONE_DTMF_7, 70, 100, ToneGenerator.TONE_DTMF_8, 70, 100,
            ToneGenerator.TONE_DTMF_9, 70, 100, ToneGenerator.TONE_DTMF_7, 70, 100,
            ToneGenerator.TONE_DTMF_8, 70, 100, ToneGenerator.TONE_DTMF_9, 70, 100,
            ToneGenerator.TONE_DTMF_7, 70, 100, ToneGenerator.TONE_DTMF_8, 70, 100,
            ToneGenerator.TONE_DTMF_9, 70, 100, ToneGenerator.TONE_DTMF_9, 70, 100
    };
    private static final int[] SND_SCORE_JACKPOT = {
            ToneGenerator.TONE_DTMF_7, 90, 105, ToneGenerator.TONE_DTMF_8, 90, 105,
            ToneGenerator.TONE_DTMF_9, 120, 140, ToneGenerator.TONE_PROP_ACK, 260, 0
    };
    private static final int[] SND_SHIP_EXIT = {
            ToneGenerator.TONE_DTMF_1, 180, 200,
            ToneGenerator.TONE_DTMF_3, 180, 200,
            ToneGenerator.TONE_DTMF_5, 180, 200,
            ToneGenerator.TONE_DTMF_8, 180, 200,
            ToneGenerator.TONE_DTMF_9, 200, 200};
    private static final int[] SND_LIGHTNING = {
            ToneGenerator.TONE_DTMF_9, 70, 90,
            ToneGenerator.TONE_DTMF_6, 70, 90,
            ToneGenerator.TONE_DTMF_3, 100, 120,
            ToneGenerator.TONE_PROP_ACK, 240, 0};
    private static final int[] SND_TELEPORT = {
            ToneGenerator.TONE_DTMF_7, 65, 35,
            ToneGenerator.TONE_DTMF_4, 75, 35,
            ToneGenerator.TONE_DTMF_9, 100, 0};
    private static final int[] SND_BOSS_BEAM = {
            ToneGenerator.TONE_DTMF_9, 110, 45,
            ToneGenerator.TONE_DTMF_8, 110, 45,
            ToneGenerator.TONE_DTMF_7, 150, 0};
    private static final int[] SND_INFERNO = {
            ToneGenerator.TONE_DTMF_5, 100, 45,
            ToneGenerator.TONE_DTMF_8, 120, 45,
            ToneGenerator.TONE_DTMF_9, 170, 0};
    private static final int[] SND_LIFE = {
            ToneGenerator.TONE_DTMF_4, 90, 90, ToneGenerator.TONE_DTMF_1, 90, 90,
            ToneGenerator.TONE_PROP_NACK, 220, 220};
    private static final int[] SND_OVER = {
            ToneGenerator.TONE_DTMF_9, 130, 180, ToneGenerator.TONE_DTMF_6, 130, 180,
            ToneGenerator.TONE_DTMF_3, 130, 180, ToneGenerator.TONE_DTMF_1, 160, 210,
            ToneGenerator.TONE_PROP_NACK, 520, 520};
    private static final int[][] SND_MARCH = {
            {ToneGenerator.TONE_DTMF_S, 55, 60}, {ToneGenerator.TONE_DTMF_7, 55, 60},
            {ToneGenerator.TONE_DTMF_4, 55, 60}, {ToneGenerator.TONE_DTMF_1, 55, 60}};
    private static final String[] DIGITS = {"0", "1", "2", "3", "4", "5"};
    private static final String[] WAVE_NAMES = {
            "BACKYARD PATROL", "CHEVRON PACK", "ALLEY AMBUSH", "KENNEL GUARD"};
    private static final String PREF_HIGH_SCORE = "high_score";
    private static final String PREF_LEADERBOARD = "leaderboard_v1";
    private static final String PREF_SOUND_MUTED = "sound_muted";

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path earPath = new Path();
    private final Path collectablePath = new Path();
    private final Random random = new Random();
    private final HashMap<Long, Shader> bossGlowCache = new HashMap<>();

    // Reused particle pool keeps boss effects allocation-free during gameplay.
    private static final int BOSS_SPARK_POOL = 120;
    private final float[] bossSparkX = new float[BOSS_SPARK_POOL];
    private final float[] bossSparkY = new float[BOSS_SPARK_POOL];
    private final float[] bossSparkVX = new float[BOSS_SPARK_POOL];
    private final float[] bossSparkVY = new float[BOSS_SPARK_POOL];
    private final long[] bossSparkStart = new long[BOSS_SPARK_POOL];
    private final int[] bossSparkLife = new int[BOSS_SPARK_POOL];
    private final int[] bossSparkColour = new int[BOSS_SPARK_POOL];
    private int bossSparkCursor = 0;
    private final float[][] bossGhostX = new float[3][3];
    private final float[][] bossGhostY = new float[3][3];
    private final long[][] bossGhostAt = new long[3][3];
    private final long[] bossGhostLastSample = new long[3];
    private final int[] bossGhostHead = new int[3];
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Enemy> pendingBosses = new ArrayList<>();
    private final ArrayList<Shot> shots = new ArrayList<>();
    private final ArrayList<InfernoShot> infernoShots = new ArrayList<>();
    private final ArrayList<Shot> dogShots = new ArrayList<>();
    private final ArrayList<Shield> shields = new ArrayList<>();
    private final ArrayList<Blast> blasts = new ArrayList<>();
    private final ArrayList<EnemyParticle> enemyParticles = new ArrayList<>();
    private final ArrayList<PawBomb> pawBombs = new ArrayList<>();
    private final ArrayList<LightningStrike> lightningStrikes = new ArrayList<>();
    private final ArrayList<BoneDrop> boneDrops = new ArrayList<>();
    private final ArrayList<ShieldDrop> shieldDrops = new ArrayList<>();
    private final ArrayList<ParachuteCat> parachuteCats = new ArrayList<>();
    private final ArrayList<PowerDrop> powerDrops = new ArrayList<>();
    private final ArrayList<Popup> popups = new ArrayList<>();
    private final ArrayList<ScoreEntry> leaderboard = new ArrayList<>();
    private final ArrayList<Integer> ricochetedPairIds = new ArrayList<>();
    private int nextShotPairId = 1;
    private final SharedPreferences prefs;
    private final Typeface condensedBold = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    private long lastFrame, lastShot, lastEnemyShot, lastBone, lastMouse, lastDiveAt,
            gameOverAt, allLivesLostAt, nameEntryAt, waveBannerAt, shakeAt, cheatBannerAt,
            hitStopUntil, muzzleFlashUntil, freezeUntil, magnetUntil, goldenFishUntil,
            reflectUntil, scoreFrenzyUntil, megaLaserUntil, nextGoldenShotAt, nextLaserTickAt,
            goldenFishEndFlashUntil;
    private Bitmap pixelBannerBmp;
    private Canvas pixelBannerCanvas;
    private final RectF pixelBannerDst = new RectF();

    private Bitmap lbZoomBmp;
    private Canvas lbZoomCanvas;
    private final RectF lbZoomDst = new RectF();

    // A small cached gameplay frame is blurred once for the between-wave sequence.
    private Bitmap transitionBackdropBmp;
    private Bitmap transitionBlurBmp;
    private Canvas transitionBackdropCanvas;
    private Canvas transitionBlurCanvas;
    private final RectF transitionBitmapDst = new RectF();

    // Start screen leaderboard zoom-out state
    private boolean lbZoomActive = false;
    private long lbZoomStartedAt = 0L;
    private long lbZoomClosingAt = 0L;
    private boolean lbZoomClosing = false;

    // TV Quality-of-Life: Pause & Sound Mute
    private boolean paused = false;
    private int levelTransition = TRANSITION_NONE;
    private long levelTransitionAt = 0L;
    private boolean bossEncounterActive = false;
    private boolean bossVictoryActive = false;
    private long bossEntryAt = 0L, bossVictoryStartedAt = 0L;
    private int bossEncounterNumber = 0, bossVictoryBonus = 0, bossVictoryType = BOSS_ROTTWEILER;
    private int bossVictoryBurstStep = 0;
    private boolean bossVictoryJackpotPlayed = false;
    private boolean bossVictoryScoreAwarded = false;
    private float lastBossX = 0.5f, lastBossY = 0.155f, bossVictoryX = 0.5f, bossVictoryY = 0.155f;
    private boolean finalSequenceStarted = false;
    private GameEvents gameEvents;
    private boolean soundMuted = false;
    private int waveCountdownSoundStep = 0;
    private long lightningFlashUntil = 0L;
    // Special weapons are stored until the player selects and fires one.
    private int storedBombs = 0, storedLightning = 0, storedMissiles = 0, storedInferno = 0;
    private int selectedWeaponType = -1, weaponSelectIndex = 0;
    private boolean weaponSelectOpen = false;

    // Phone-only touch controls and hidden wave-testing panel.
    private boolean touchMode = false, waveSelectorOpen = false, testRun = false;
    private int selectedTestWave = 1, selectedTestDifficulty = DIFF_MEDIUM;
    private int cornerTapCount = 0;
    private long lastCornerTap = 0L;
    private boolean touchInvincible = false;
    private boolean touchLeft = false, touchRight = false, touchFire = false;
    private boolean testCollectablesEnabled = true, testItemMenuOpen = false;
    private boolean selectorOptionsOpen = false, testItemOptionsOpen = false;
    private int selectorFocus = 0, selectorOptionIndex = 0, selectorScrollOffset = 0, pauseCursor = 0, testItemCursor = 0;
    private int testItemSection = 0, testItemOption = 0, testItemScrollOffset = 0;
    private float testMenuTouchDownY = 0f;
    private boolean testMenuTouchMoved = false;
    private int selectedTestPattern = -1;
    private int titleDownCount = 0;
    private long titleDownLastAt = 0L;

    // Latest top-10 entry highlight
    private String latestEntryInitials = null;
    private int latestEntryScore = -1;
    private String latestEntryDiff = null;

    private float shakePower = 0f;
    private boolean running = true, left, right, newRecord = false;
    private int mode = MODE_TITLE;
    private int difficulty = DIFF_MEDIUM;
    private int diffCursor = DIFF_MEDIUM;
    private int waveMoveMode = MOVE_CLASSIC;

    // 3-letter top-10 initials entry state
    private final char[] entryLetters = {'A', 'A', 'A'};
    private final boolean[] entryTouched = {false, false, false};
    private int entrySlot = 0;

    private float playerX = 0.5f, playerY, formationDir = 1f;
    private float demoTargetX = 0.5f;
    private long demoNextDecision = 0L;
    private int demoWave = 1;
    private int score = 0, lives = 3, wave = 1, highScore = 0, prevBest = 0;
    private float enemySpeed = 0.000055f, stepDown = 0.025f;
    private long enemyFireInterval = 850L;
    private float enemyShotSpeed = 0.00043f;

    // Active 15-second player shield & Bowtie Yarn Overcharge
    private long shieldUntil = 0L, goldShieldUntil = 0L;
    private long overchargeUntil = 0L;
    private long infernoUntil = 0L, nextInfernoShotAt = 0L;
    private long rapidFireUntil = 0L, tripleShotUntil = 0L;
    private int killStreak = 0;
    private long comboUntil = 0L;
    private long formationBreakUntil = 0L;
    private long lastSpecialEnemyMoveAt = 0L;
    private Enemy lastSpiralDiver = null;
    private float specialDropY = 0f, specialDropShown = 0f;

    // Cheat code tracking (once per wave/level)
    private int cheatIndex = 0, shieldCheatIndex = 0, overchargeCheatIndex = 0;
    private boolean cheatUsedThisWave = false;
    private String cheatMessage = "CHEAT ACTIVATED!";

    // Top flying bonus bone state
    private float boneX = -1f, boneY = BONE_TOP_Y, boneDir = 1f, boneSpeed = 0.00022f, bonePhase = 0f;
    private int boneValue = 200;

    // Bonus mouse state (early on to start, then very rarely)
    private boolean spawnedInitialMouse = false;
    private float mouseX = -1f, mouseY = MOUSE_TOP_Y, mouseDir = 1f, mouseSpeed = 0.00024f, mousePhase = 0f;

    private long hitAt = -1000000L;      // when Charlie was last hit
    private boolean charlieGone = false; // true after the final life is lost to a bullet
    private long lastMarch;
    private int marchStep;
    private final int[] rowColours = {Color.rgb(255, 170, 90), Color.rgb(235, 205, 130),
            Color.rgb(180, 190, 210), Color.rgb(180, 145, 220)};
    private final int navy = Color.rgb(5, 9, 25), blue = Color.rgb(45, 170, 255),
            gold = Color.rgb(255, 205, 80), white = Color.rgb(235, 242, 255),
            coral = Color.rgb(255, 105, 95), mint = Color.rgb(110, 235, 175),
            catBlack = Color.rgb(22, 24, 32), catWhite = Color.rgb(245, 248, 255),
            outlineShadow = Color.rgb(120, 165, 235);

    // audio state (soundUntil/soundPrio are only used from the UI thread; tone only on the audio thread)
    private HandlerThread audioThread;
    private Handler audioHandler;
    private ToneGenerator tone;
    private long soundUntil;
    private int soundPrio;

    private final Handler.Callback audioCallback = new Handler.Callback() {
        @Override public boolean handleMessage(Message m) {
            try {
                if (m.what == MSG_INIT) {
                    if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME);
                } else if (tone != null) {
                    if (m.what == MSG_TONE) tone.startTone(m.arg1, m.arg2);
                    else if (m.what == MSG_STOP) tone.stopTone();
                }
            } catch (RuntimeException e) {
                // audio unavailable: the game simply carries on silently
            }
            return true;
        }
    };

    public ArcadeView(Context c) {
        super(c);
        setFocusable(true);
        prefs = c.getSharedPreferences("charlies_arcade", Context.MODE_PRIVATE);
        soundMuted = prefs.getBoolean(PREF_SOUND_MUTED, false);
        loadLeaderboard();
        highScore = prefs.getInt(PREF_HIGH_SCORE, 0);
        if (!leaderboard.isEmpty()) {
            highScore = Math.max(highScore, leaderboard.get(0).score);
        }
        setupTitleScreen();
    }

    private void loadLeaderboard() {
        leaderboard.clear();
        String raw = prefs.getString(PREF_LEADERBOARD, null);
        if (raw != null && !raw.isEmpty()) {
            String[] items = raw.split(";");
            for (String item : items) {
                String[] parts = item.split("\\|");
                if (parts.length >= 3) {
                    try {
                        int pts = Integer.parseInt(parts[1]);
                        String name = parts[0];
                        String diff = parts[2];
                        leaderboard.add(new ScoreEntry(name, pts, diff));
                    } catch (NumberFormatException ignored) {
                        // skip malformed entry
                    }
                }
            }
        }
        if (leaderboard.isEmpty()) {
            leaderboard.add(new ScoreEntry("C.A.T", 1200, "Medium"));
            leaderboard.add(new ScoreEntry("D.O.G", 900, "Easy"));
            leaderboard.add(new ScoreEntry("B.A.R", 650, "Hard"));
        }
        sortAndTrimLeaderboard();
    }

    private void saveLeaderboard() {
        sortAndTrimLeaderboard();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < leaderboard.size(); i++) {
            ScoreEntry e = leaderboard.get(i);
            if (i > 0) sb.append(';');
            sb.append(e.initials).append('|').append(e.score).append('|').append(e.difficulty);
        }
        prefs.edit()
                .putString(PREF_LEADERBOARD, sb.toString())
                .putInt(PREF_HIGH_SCORE, highScore)
                .apply();
    }

    private void sortAndTrimLeaderboard() {
        Collections.sort(leaderboard, new Comparator<ScoreEntry>() {
            @Override public int compare(ScoreEntry a, ScoreEntry b) {
                return Integer.compare(b.score, a.score);
            }
        });
        while (leaderboard.size() > 10) {
            leaderboard.remove(leaderboard.size() - 1);
        }
    }

    private boolean qualifiesForTop10(int finalScore) {
        if (finalScore <= 0) return false;
        if (leaderboard.size() < 10) return true;
        return finalScore > leaderboard.get(leaderboard.size() - 1).score;
    }

    private String formatInitials(char[] chars, boolean[] touched) {
        char c0 = (touched != null && touched[0]) ? chars[0] : ' ';
        char c1 = (touched != null && touched[1]) ? chars[1] : ' ';
        char c2 = (touched != null && touched[2]) ? chars[2] : ' ';
        return "" + c0 + "." + c1 + "." + c2;
    }

    private String formatOrdinal(int oneBasedRank) {
        if (oneBasedRank == 1) return "1st";
        if (oneBasedRank == 2) return "2nd";
        if (oneBasedRank == 3) return "3rd";
        return oneBasedRank + "th";
    }

    private void resetTransientEntities() {
        shots.clear(); dogShots.clear(); infernoShots.clear(); blasts.clear(); enemyParticles.clear();
        pendingBosses.clear();
        bossEncounterActive = false; bossVictoryActive = false;
        bossEntryAt = bossVictoryStartedAt = 0L;
        bossEncounterNumber = bossVictoryBonus = bossVictoryBurstStep = 0;
        bossVictoryJackpotPlayed = false;
        bossVictoryScoreAwarded = false;
        pawBombs.clear(); lightningStrikes.clear();
        boneDrops.clear(); shieldDrops.clear(); parachuteCats.clear(); powerDrops.clear(); popups.clear();
        ricochetedPairIds.clear();
        boneX = -1f; mouseX = -1f;
        shieldUntil = goldShieldUntil = 0L;
        overchargeUntil = 0L;
        infernoUntil = nextInfernoShotAt = 0L;
        rapidFireUntil = 0L;
        tripleShotUntil = 0L;
        freezeUntil = magnetUntil = goldenFishUntil = reflectUntil = 0L;
        scoreFrenzyUntil = megaLaserUntil = nextGoldenShotAt = nextLaserTickAt = 0L;
        goldenFishEndFlashUntil = 0L;
        killStreak = 0; comboUntil = formationBreakUntil = lastSpecialEnemyMoveAt = 0L;
        lastSpiralDiver = null;
        hitStopUntil = 0L;
        touchInvincible = false;
        bossSparkCursor = 0;
        for (int i = 0; i < BOSS_SPARK_POOL; i++) bossSparkLife[i] = 0;
        for (int i = 0; i < 3; i++) {
            bossGhostLastSample[i] = 0L;
            bossGhostHead[i] = 0;
            for (int j = 0; j < 3; j++) bossGhostAt[i][j] = 0L;
        }
        lightningFlashUntil = 0L;
        muzzleFlashUntil = 0L;
        paused = false;
        weaponSelectOpen = false;
        storedBombs = storedLightning = storedMissiles = storedInferno = 0;
        selectedWeaponType = -1;
        weaponSelectIndex = 0;
        cheatIndex = 0;
        shieldCheatIndex = 0;
        overchargeCheatIndex = 0;
        cheatUsedThisWave = false;
        cheatBannerAt = 0L;
        cheatMessage = "CHEAT ACTIVATED!";
        lbZoomActive = false;
        lbZoomClosing = false;
        lbZoomStartedAt = 0L;
        lbZoomClosingAt = 0L;
    }

    private void setupTitleScreen() {
        levelTransition = TRANSITION_NONE;
        finalSequenceStarted = false;
        pendingBosses.clear(); bossEncounterActive = false; bossVictoryActive = false;
        score = 0; lives = 3; wave = 1; demoWave = 1;
        mode = MODE_TITLE;
        newRecord = false;
        prevBest = highScore;
        left = false; right = false;
        playerX = .5f; demoTargetX = .5f; demoNextDecision = 0L;
        resetTransientEntities();
        hitAt = -1000000L; charlieGone = false; lastMarch = 0; marchStep = 0;
        gameOverAt = 0; allLivesLostAt = 0; nameEntryAt = 0; waveBannerAt = 0; shakeAt = 0;
        long now = SystemClock.uptimeMillis();
        lastBone = now - 5000L;
        lastMouse = now - 16000L;
        lastDiveAt = now;
        spawnedInitialMouse = false;
        stopSounds();
        makeWave(false);
    }

    private void startRunWithDifficulty(int chosenDiff) {
        levelTransition = TRANSITION_NONE;
        finalSequenceStarted = false;
        difficulty = chosenDiff;
        testRun = false;
        testItemMenuOpen = false;
        pauseCursor = 0;
        score = 0; lives = startingLivesForDifficulty(chosenDiff); wave = 1;
        mode = MODE_PLAYING;
        newRecord = false;
        prevBest = highScore;
        left = false; right = false;
        playerX = .5f;
        resetTransientEntities();
        hitAt = -1000000L; charlieGone = false; lastMarch = 0; marchStep = 0;
        gameOverAt = 0; allLivesLostAt = 0; nameEntryAt = 0; shakeAt = 0;
        stopSounds();
        long now = SystemClock.uptimeMillis();
        lastBone = now - 3500L;
        lastMouse = now - 15000L;
        lastDiveAt = now;
        spawnedInitialMouse = false;
        makeWave(false);
        beginLevelIntroduction(now);
    }

    private void beginLevelIntroduction(long now) {
        levelTransition = TRANSITION_WAVE_INTRO;
        levelTransitionAt = now;
        waveBannerAt = now;
        lastDiveAt = now;
        left = false;
        right = false;
        waveCountdownSoundStep = 0;
    }

    // Starting lives give each difficulty a clear, beginner-friendly identity.
    private int startingLivesForDifficulty(int chosenDiff) {
        if (chosenDiff == DIFF_EASY) return 5;
        if (chosenDiff == DIFF_HARD) return 3;
        return 4;
    }

    // ~25-30% easier on Easy compared to prior tuning; Medium and Hard untouched
    private float diffSpeedMult() {
        if (difficulty == DIFF_EASY) return 0.52f;
        if (difficulty == DIFF_HARD) return 1.18f;
        return 1.0f;
    }

    private float diffFireIntervalMult() {
        if (difficulty == DIFF_EASY) return 1.62f;
        if (difficulty == DIFF_HARD) return 0.82f;
        return 1.0f;
    }

    private float diffShotSpeedMult() {
        if (difficulty == DIFF_EASY) return 0.58f;
        if (difficulty == DIFF_HARD) return 1.16f;
        return 1.0f;
    }

    private void makeWave(boolean announce) {
        enemies.clear();
        pendingBosses.clear();
        bossEncounterActive = false;
        bossVictoryActive = false;
        bossEncounterNumber = 0;
        bossEntryAt = bossVictoryStartedAt = 0L;
        bossVictoryBurstStep = 0;
        bossVictoryJackpotPlayed = false;
        bossVictoryScoreAwarded = false;
        shields.clear();
        dogShots.clear();
        parachuteCats.clear();
        powerDrops.clear();
        pawBombs.clear();
        lightningStrikes.clear();
        lastSpecialEnemyMoveAt = SystemClock.uptimeMillis();
        formationBreakUntil = 0L;
        lastSpiralDiver = null;
        specialDropY = 0f;
        specialDropShown = 0f;
        boneX = -1f;
        mouseX = -1f;
        cheatIndex = 0;
        shieldCheatIndex = 0;
        overchargeCheatIndex = 0;
        cheatUsedThisWave = false;

        if (testRun && selectedTestPattern >= 0) {
            waveMoveMode = selectedTestPattern;
        } else if (wave == 20 && !testRun) {
            // The final boss trio keeps its normal formation, while bomber attacks
            // are layered into the wave by alternating dive and spiral behaviour.
            waveMoveMode = MOVE_DIVE_BOMBERS;
        } else if (wave >= 4 && wave % 4 != 0) {
            int[] pool = {
                    MOVE_ALTERNATING_ROWS,
                    MOVE_SINE_WEAVE,
                    MOVE_ACCORDION,
                    MOVE_DIVE_BOMBERS,
                    MOVE_SWARM,
                    MOVE_PINCER,
                    MOVE_SPIRAL,
                    MOVE_FORMATION_BREAK,
                    MOVE_ZIGZAG,
                    MOVE_SPIRAL_DIVERS
            };
            waveMoveMode = pool[random.nextInt(pool.length)];
        } else {
            waveMoveMode = MOVE_CLASSIC;
        }

        boolean gravityPhantomSpecialWave = wave == GRAVITY_PHANTOM_WAVE;
        int pattern = gravityPhantomSpecialWave ? 2 : (wave - 1) % 4;
        int cols = 8;
        float startX = 0.13f, stepX = 0.105f;
        float baseY = 0.21f, stepY = 0.088f;

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < cols; col++) {
                boolean include = true;
                float yOffset = 0f;
                int hp = 1;

                if (pattern == 1) {
                    float distFromCenter = Math.abs(col - 3.5f);
                    yOffset = (3.5f - distFromCenter) * 0.016f;
                    if (row == 0 && (col == 0 || col == 7)) include = false;
                } else if (pattern == 2) {
                    if ((row + col) % 2 == 1 && row < 3) include = false;
                    if (row == 3 && (col == 2 || col == 5)) hp = 2;
                } else if (pattern == 3) {
                    if (col == 3 || col == 4) {
                        if (row == 0 || row == 2) include = false;
                    }
                    if (row == 3 && col % 2 == 0) hp = 2;
                }

                if (!gravityPhantomSpecialWave && wave >= 5 && row == 3 && col % 3 == 1) hp = 2;

                if (include) {
                    float ex = startX + col * stepX;
                    float ey = baseY + row * stepY + yOffset;
                    Enemy en = new Enemy(ex, ey, row, col, hp, false);
                    en.baseX = ex;
                    en.baseY = ey;
                    en.rowDir = (waveMoveMode == MOVE_ALTERNATING_ROWS)
                            ? ((row % 2 == 0) ? 1f : -1f)
                            : ((wave % 2 == 1) ? 1f : -1f);
                    enemies.add(en);
                }
            }
        }

        // Wave 5 is the dedicated Gravity + Phantom special wave:
        // Gravity enemies occupy the top half and independently phasing Phantoms the bottom.
        if (gravityPhantomSpecialWave) {
            long phantomStart = SystemClock.uptimeMillis();
            for (Enemy e : enemies) {
                if (e.row < 2) {
                    e.specialType = SPECIAL_GRAVITY;
                } else {
                    e.specialType = SPECIAL_PHANTOM;
                    // Different start offsets prevent the Phantom rows phasing together.
                    e.phantomCycleAt = phantomStart - random.nextInt((int) PHANTOM_CYCLE_MS);
                }
            }
        } else if (wave >= 4) {
            // Specialist enemies are introduced from wave 4. Teleporters remain,
            // while Gravity and Phantom enemies take the place of the old laser chargers.
            ArrayList<Enemy> candidates = new ArrayList<>();
            for (Enemy e : enemies) if (!e.isBoss) candidates.add(e);
            Collections.shuffle(candidates, random);
            int teleporterCount = wave <= 5 ? 2 : wave <= 8 ? 3 : wave <= 11 ? 4 : wave <= 15 ? 5 : 6;
            for (int i = 0; i < candidates.size() && i < teleporterCount; i++) {
                Enemy e = candidates.get(i);
                e.canTeleport = true;
                // Teleporters stay on their original side of the formation.
                e.teleportMinX = e.baseX < 0.5f ? 0.07f : 0.51f;
                e.teleportMaxX = e.baseX < 0.5f ? 0.49f : 0.93f;
            }
            int next = Math.min(teleporterCount, candidates.size());
            int gravityCount = candidates.size() >= 28 ? 2 : 1;
            for (int i = 0; i < gravityCount && next < candidates.size(); i++, next++) {
                Enemy gravity = candidates.get(next);
                gravity.specialType = SPECIAL_GRAVITY;
                gravity.hp = 1;
                gravity.maxHp = 1;
            }
            if (next < candidates.size()) {
                Enemy phantom = candidates.get(next);
                phantom.specialType = SPECIAL_PHANTOM;
                phantom.hp = 1;
                phantom.maxHp = 1;
                phantom.phantomCycleAt = SystemClock.uptimeMillis();
            }
        }

        // Boss encounters now follow the ordinary enemies, then fight without minions.
        if (mode == MODE_PLAYING && wave >= 4 && wave % 4 == 0) {
            int bossEncounter = wave / 4;
            bossEncounterNumber = bossEncounter;
            int bossBodyBase = difficulty == DIFF_EASY ? 5 : difficulty == DIFF_MEDIUM ? 7 : 9;
            int bossHp = bossBodyBase + Math.max(0, bossEncounter - 1) * 2;
            long nowSpawn = SystemClock.uptimeMillis();
            if (bossEncounter <= 3) {
                int bType = (bossEncounter == 1) ? BOSS_ROTTWEILER
                        : (bossEncounter == 2) ? BOSS_BULLDOG
                        : BOSS_DOBERMAN;
                Enemy boss = new Enemy(0.5f, 0.155f, 3, 4, bossHp, true);
                boss.bossType = bType;
                setBossDefences(boss, bossEncounter);
                boss.baseX = 0.5f;
                boss.baseY = 0.155f;
                boss.rowDir = random.nextBoolean() ? 1f : -1f;
                boss.nextBossFireAt = nowSpawn + 900L;
                if (bType == BOSS_DOBERMAN) boss.nextBossTeleportAt = nowSpawn + 5200L;
                pendingBosses.add(boss);
            } else if (bossEncounter == 4) {
                // Level 16: two distinct bosses.
                int firstType = random.nextInt(3);
                int secondType = (firstType + 1 + random.nextInt(2)) % 3;
                int dualHp = Math.max(6, (int) (bossHp * 0.72f));
                addBossToWave(0.32f, 0.150f, 2, firstType, dualHp, nowSpawn + 850L);
                addBossToWave(0.68f, 0.165f, 6, secondType, dualHp, nowSpawn + 1450L);
            } else {
                // Level 20 onward: all three boss types enter together.
                int trioHp = Math.max(5, (int) (bossHp * 0.58f));
                addBossToWave(0.22f, 0.150f, 1, BOSS_ROTTWEILER, trioHp, nowSpawn + 750L);
                addBossToWave(0.50f, 0.135f, 4, BOSS_BULLDOG, trioHp, nowSpawn + 1250L);
                addBossToWave(0.78f, 0.150f, 7, BOSS_DOBERMAN, trioHp, nowSpawn + 1750L);
            }
        }

        int shieldCount = (pattern == 2) ? 3 : 4;
        int shieldHp = Math.max(3, 5 - (wave / 4));
        if (shieldCount == 3) {
            for (int i = 0; i < 3; i++) {
                Shield s = new Shield(0.22f + i * 0.28f, 0.79f);
                s.hp = shieldHp;
                shields.add(s);
            }
        } else {
            for (int i = 0; i < 4; i++) {
                Shield s = new Shield(0.17f + i * 0.22f, 0.79f);
                s.hp = shieldHp;
                shields.add(s);
            }
        }

        formationDir = (wave % 2 == 1) ? 1f : -1f;
        float baseEnemySpeed = Math.min(0.000145f, 0.000046f + wave * 0.0000095f);
        float openingSpeed = wave == 1 ? 0.76f : wave == 2 ? 0.84f : wave == 3 ? 0.92f : 1.0f;
        enemySpeed = baseEnemySpeed * diffSpeedMult() * openingSpeed;
        stepDown = Math.min(0.020f, 0.0105f + wave * 0.00042f) * (wave <= 3 ? 0.88f : 1.0f);
        long baseFire = Math.max(360L, 860L - wave * 48L);
        float openingFireDelay = wave == 1 ? 1.45f : wave == 2 ? 1.32f : wave == 3 ? 1.16f : 1.0f;
        enemyFireInterval = Math.max(260L, (long) (baseFire * diffFireIntervalMult() * openingFireDelay));
        float baseShotSpeed = Math.min(0.00072f, 0.00042f + wave * 0.000022f);
        float openingShotSpeed = wave == 1 ? 0.78f : wave == 2 ? 0.86f : wave == 3 ? 0.94f : 1.0f;
        enemyShotSpeed = baseShotSpeed * diffShotSpeedMult() * openingShotSpeed;

        if (announce && mode == MODE_PLAYING) {
            long now = SystemClock.uptimeMillis();
            waveBannerAt = now;
            lastDiveAt = now;
        }
    }

    private void setBossDefences(Enemy boss, int bossEncounter) {
        int shieldBase = difficulty == DIFF_EASY ? 6 : difficulty == DIFF_MEDIUM ? 8 : 10;
        boss.maxShieldHp = shieldBase + Math.max(0, bossEncounter - 1);
        boss.bossShieldHp = boss.maxShieldHp;
        if (boss.bossType == BOSS_DOBERMAN) {
            boss.nextBossBeamAt = SystemClock.uptimeMillis() + 5200L + random.nextInt(1800);
        }
    }

    private void damageEnemy(Enemy enemy, int damage, long now) {
        int remaining = Math.max(1, damage);
        if (enemy.isBoss && enemy.bossShieldHp > 0) {
            int absorbed = Math.min(enemy.bossShieldHp, remaining);
            enemy.bossShieldHp -= absorbed;
            remaining -= absorbed;
            enemy.flashUntil = now + 150L;
            addBlast(enemy.x, enemy.y, Color.rgb(90, 255, 150), false, now);
            if (enemy.bossShieldHp == 0) {
                addBlast(enemy.x, enemy.y, Color.rgb(120, 255, 170), true, now);
                addPopup(enemy.x, enemy.y - .075f, "BOSS SHIELD BROKEN!", mint);
                triggerShake(now, .32f);
                playSound(PRIO_HIT, SND_ARMOR);
            }
        }
        if (remaining > 0) enemy.hp -= remaining;
        enemy.flashUntil = now + 140L;
    }

    private void addBossToWave(float x, float y, int col, int type, int hp, long fireAt) {
        Enemy boss = new Enemy(x, y, 3, col, hp, true);
        boss.bossType = type;
        setBossDefences(boss, wave / 4);
        boss.baseX = x;
        boss.baseY = y;
        boss.rowDir = random.nextBoolean() ? 1f : -1f;
        boss.nextBossFireAt = fireAt;
        if (type == BOSS_DOBERMAN) boss.nextBossTeleportAt = SystemClock.uptimeMillis() + 5200L;
        pendingBosses.add(boss);
    }

    public void setGameEvents(GameEvents events) { gameEvents = events; }

    public void returnToTitleAfterFinalVideo() {
        finalSequenceStarted = false;
        levelTransition = TRANSITION_NONE;
        setupTitleScreen();
        invalidate();
    }

    public void pauseGame() { running = false; left = false; right = false; stopSounds(); }
    public void resumeGame() { running = true; lastFrame = SystemClock.uptimeMillis(); invalidate(); }

    public boolean isEnteringName() {
        return mode == MODE_NAME_ENTRY;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAudio();
    }

    @Override protected void onDetachedFromWindow() {
        stopAudio();
        super.onDetachedFromWindow();
    }

    private void toggleSoundMute() {
        soundMuted = !soundMuted;
        prefs.edit().putBoolean(PREF_SOUND_MUTED, soundMuted).apply();
        if (soundMuted) {
            stopSounds();
        } else {
            playSound(PRIO_NOTE, SND_BONE_APPEAR);
        }
    }

    public boolean handleKey(int key, boolean down) {
        if (bossVictoryActive) return true;
        if (!down) {
            if (finalSequenceStarted) return true;
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) { left = false; return true; }
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) { right = false; return true; }
            return false;
        }

        if (finalSequenceStarted) return true;

        if (waveSelectorOpen) {
            boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE;
            if (key == KeyEvent.KEYCODE_BACK) {
                if (selectorOptionsOpen) { selectorOptionsOpen = false; selectorScrollOffset = 0; }
                else waveSelectorOpen = false;
                invalidate(); return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                    || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                int count = selectorOptionsOpen ? selectorOptionCount(selectorFocus) : 6;
                if (!selectorOptionsOpen) {
                    selectorFocus = moveTestGridSelection(selectorFocus, key, count);
                } else {
                    selectorOptionIndex = moveTestGridSelection(selectorOptionIndex, key, count);
                    keepSelectorSelectionVisible();
                }
                invalidate(); return true;
            }
            if (ok) {
                if (selectorOptionsOpen) {
                    applyWaveSelectorOption();
                    selectorOptionsOpen = false;
                } else if (selectorFocus <= 3) {
                    selectorOptionsOpen = true;
                    selectorOptionIndex = currentWaveSelectorOption(selectorFocus);
                    selectorScrollOffset = 0;
                    keepSelectorSelectionVisible();
                } else if (selectorFocus == 4) {
                    waveSelectorOpen = false;
                    selectorOptionsOpen = false;
                    startRunWithDifficulty(selectedTestDifficulty);
                    testRun = true;
                    wave = selectedTestWave;
                    makeWave(true);
                    score = 0;
                    prevBest = highScore;
                } else {
                    waveSelectorOpen = false;
                    selectorOptionsOpen = false;
                }
                invalidate(); return true;
            }
            return true;
        }

        if (testItemMenuOpen) {
            boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE;
            if (key == KeyEvent.KEYCODE_BACK) {
                if (testItemOptionsOpen) {
                    testItemOptionsOpen = false;
                    testItemScrollOffset = 0;
                } else testItemMenuOpen = false;
            } else if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                    || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                int count = testItemOptionsOpen ? testItemOptionCount() : TEST_ITEM_SECTION_NAMES.length;
                if (!testItemOptionsOpen) {
                    testItemSection = moveTestGridSelection(testItemSection, key, count);
                    testItemOption = 0;
                    testItemScrollOffset = 0;
                    syncTestItemCursor();
                } else {
                    testItemOption = moveTestGridSelection(testItemOption, key, count);
                    keepTestItemSelectionVisible();
                    syncTestItemCursor();
                }
            } else if (ok) {
                if (!testItemOptionsOpen) {
                    testItemOptionsOpen = true;
                    testItemOption = 0;
                    testItemScrollOffset = 0;
                    syncTestItemCursor();
                } else {
                    if (testItemSection == 4) {
                        applyTestWavePatternOption(testItemOption);
                    } else if (testItemSection == 5) {
                        toggleTestInvincibility(SystemClock.uptimeMillis());
                    } else {
                        activateTestItem(testItemCursor);
                    }
                }
            }
            invalidate(); return true;
        }

        if (mode == MODE_TITLE) {
            long now = SystemClock.uptimeMillis();
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (now - titleDownLastAt > 3500L) titleDownCount = 0;
                titleDownLastAt = now;
                titleDownCount++;
                if (titleDownCount >= 10) titleDownCount = 10;
                if (titleDownCount == 10) { invalidate(); }
                else if (titleDownCount > 10) titleDownCount = 10;
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP && titleDownCount == 10 && now - titleDownLastAt <= 3500L) {
                titleDownCount = 0; waveSelectorOpen = true; selectorOptionsOpen = false; selectorFocus = 0; invalidate(); return true;
            }
            if (key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_DOWN) titleDownCount = 0;
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                lbZoomActive = true;
                lbZoomClosing = false;
                lbZoomStartedAt = now;
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                invalidate();
                return true;
            }
            if ((key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_BACK) && lbZoomActive) {
                if (!lbZoomClosing) {
                    lbZoomClosing = true;
                    lbZoomClosingAt = now;
                }
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                    || key == KeyEvent.KEYCODE_VOLUME_MUTE) {
                toggleSoundMute();
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE) {
                lbZoomActive = false;
                lbZoomClosing = false;
                diffCursor = difficulty;
                mode = MODE_DIFFICULTY;
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                invalidate();
                return true;
            }
            return false;
        }

        if (mode == MODE_DIFFICULTY) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                diffCursor = (diffCursor + 2) % 3;
                playSound(PRIO_MARCH, SND_MARCH[0]);
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                diffCursor = (diffCursor + 1) % 3;
                playSound(PRIO_MARCH, SND_MARCH[1]);
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                toggleSoundMute();
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_BACK) {
                mode = MODE_TITLE;
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE) {
                startRunWithDifficulty(diffCursor);
                invalidate();
                return true;
            }
            return false;
        }

        if (mode == MODE_NAME_ENTRY) {
            if (SystemClock.uptimeMillis() - nameEntryAt < NAME_ENTRY_LOCK_MS) {
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                char cur = entryTouched[entrySlot] ? entryLetters[entrySlot] : 'A';
                entryLetters[entrySlot] = (cur == 'Z') ? 'A' : (char) (cur + 1);
                entryTouched[entrySlot] = true;
                playSound(PRIO_MARCH, SND_MARCH[0]);
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                char cur = entryTouched[entrySlot] ? entryLetters[entrySlot] : 'A';
                entryLetters[entrySlot] = (cur == 'A') ? 'Z' : (char) (cur - 1);
                entryTouched[entrySlot] = true;
                playSound(PRIO_MARCH, SND_MARCH[1]);
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
                entrySlot = (entrySlot + 2) % 3;
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                entrySlot = (entrySlot + 1) % 3;
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE) {
                if (!entryTouched[entrySlot]) {
                    entryLetters[entrySlot] = 'A';
                    entryTouched[entrySlot] = true;
                }
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                if (entrySlot < 2) {
                    entrySlot++;
                } else {
                    commitTop10EntryAndGameOver();
                }
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_BACK) {
                for (int i = entrySlot; i < 3; i++) {
                    if (!entryTouched[i]) {
                        entryLetters[i] = ' ';
                    }
                }
                commitTop10EntryAndGameOver();
                invalidate();
                return true;
            }
            return true;
        }

        if (mode == MODE_GAME_OVER) {
            if (testRun && key == KeyEvent.KEYCODE_BACK) { setupTitleScreen(); invalidate(); return true; }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE) {
                if (SystemClock.uptimeMillis() - gameOverAt >= GAME_OVER_LOCK_MS) {
                    setupTitleScreen();
                    invalidate();
                }
                return true;
            }
            return false;
        }

        // Special-weapon selection has its own paused overlay and controls.
        if (weaponSelectOpen) {
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                int available = countAvailableWeaponTypes();
                if (available > 0) {
                    int direction = key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1;
                    weaponSelectIndex = (weaponSelectIndex + direction + available) % available;
                }
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                    || key == KeyEvent.KEYCODE_SPACE) {
                selectedWeaponType = weaponTypeAtAvailableIndex(weaponSelectIndex);
                weaponSelectOpen = false;
                paused = false;
                lastFrame = SystemClock.uptimeMillis();
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                invalidate();
                return true;
            }
            if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                weaponSelectOpen = false;
                paused = false;
                lastFrame = SystemClock.uptimeMillis();
                invalidate();
                return true;
            }
            return true;
        }

        // MODE_PLAYING: Quick Pause handling for TV play
        if (paused) {
            if (testRun && (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                    || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                pauseCursor = movePauseGridSelection(pauseCursor, key);
                invalidate(); return true;
            }
            if (!testRun && key == KeyEvent.KEYCODE_DPAD_UP) { pauseCursor = Math.max(0, pauseCursor - 1); invalidate(); return true; }
            if (!testRun && key == KeyEvent.KEYCODE_DPAD_DOWN) { pauseCursor = Math.min(1, pauseCursor + 1); invalidate(); return true; }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                    || key == KeyEvent.KEYCODE_VOLUME_MUTE) { toggleSoundMute(); invalidate(); return true; }
            if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                paused = false; lastFrame = SystemClock.uptimeMillis(); invalidate(); return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_SPACE) {
                if (pauseCursor == 0) { paused = false; lastFrame = SystemClock.uptimeMillis(); playSound(PRIO_NOTE, SND_BONE_APPEAR); }
                else if (testRun && pauseCursor == 1) { testItemMenuOpen = true; testItemOptionsOpen = false; testItemSection = 0; testItemOption = 0; testItemScrollOffset = 0; syncTestItemCursor(); }
                else if (testRun && pauseCursor == 2) { paused = false; wave = selectedTestWave; startRunWithDifficulty(difficulty); testRun = true; wave = selectedTestWave; makeWave(true); }
                else if (testRun && pauseCursor == 3) {
                    paused = false;
                    finalSequenceStarted = true;
                    if (gameEvents != null) gameEvents.onFinalVideoRequested();
                }
                else { paused = false; setupTitleScreen(); }
                invalidate(); return true;
            }
            return true;
        }

        if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || key == KeyEvent.KEYCODE_MENU) {
            paused = true;
            pauseCursor = 0;
            left = false;
            right = false;
            stopSounds();
            invalidate();
            return true;
        }

        if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
            requestWeaponSelection();
            invalidate();
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_LEFT
                || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            processCheatKey(key);
        }

        if (key == KeyEvent.KEYCODE_DPAD_LEFT) { left = true; return true; }
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) { right = true; return true; }
        if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_SPACE) {
            fire();
            return true;
        }
        return false;
    }

    private int advanceCheatSequence(int key, int[] sequence, int progress) {
        if (key == sequence[progress]) {
            progress++;
            return progress == sequence.length ? -1 : progress;
        }
        return key == sequence[0] ? 1 : 0;
    }

    private boolean processCheatKey(int key) {
        if (cheatUsedThisWave) return false;

        cheatIndex = advanceCheatSequence(key, CHEAT_LIVES_SEQ, cheatIndex);
        shieldCheatIndex = advanceCheatSequence(key, CHEAT_SHIELD_SEQ, shieldCheatIndex);
        overchargeCheatIndex = advanceCheatSequence(key, CHEAT_OVERCHARGE_SEQ, overchargeCheatIndex);
        boolean sequenceInProgress = cheatIndex > 0 || shieldCheatIndex > 0 || overchargeCheatIndex > 0;

        long now = SystemClock.uptimeMillis();
        if (cheatIndex == -1) {
            lives += 3;
            cheatMessage = "CHEAT! +3 LIVES";
        } else if (shieldCheatIndex == -1) {
            shieldUntil = now + SHIELD_DURATION_MS;
            goldShieldUntil = 0L;
            cheatMessage = "CHEAT! CAT SHIELD";
        } else if (overchargeCheatIndex == -1) {
            overchargeUntil = now + OVERCHARGE_DURATION_MS;
            cheatMessage = "CHEAT! YARN OVERCHARGE";
        } else {
            return sequenceInProgress;
        }

        cheatIndex = 0;
        shieldCheatIndex = 0;
        overchargeCheatIndex = 0;
        cheatUsedThisWave = true;
        cheatBannerAt = now;
        triggerShake(now, 0.55f);
        addPopup(playerX, playerY - 0.06f, cheatMessage, mint);
        playSound(PRIO_LIFE, SND_CHEAT);
        return true;
    }

    private void commitTop10EntryAndGameOver() {
        String formattedName = formatInitials(entryLetters, entryTouched);
        latestEntryInitials = formattedName;
        latestEntryScore = score;
        latestEntryDiff = DIFF_LABELS[difficulty];
        leaderboard.add(new ScoreEntry(formattedName, score, DIFF_LABELS[difficulty]));
        saveLeaderboard();
        gameOverAt = SystemClock.uptimeMillis();
        mode = MODE_GAME_OVER;
        playSound(PRIO_OVER, SND_OVER);
    }

    private void fire() {
        long now = SystemClock.uptimeMillis();
        long cooldown = now < rapidFireUntil ? 115L : (now < tripleShotUntil ? 155L : (isOvercharged(now) ? 215L : 270L));
        if (now - lastShot < cooldown) return;
        if (charlieDown(now)) return;
        lastShot = now;
        muzzleFlashUntil = now + 135L;
        if (selectedWeaponType != -1 && getStoredWeaponCount(selectedWeaponType) > 0) {
            int weapon = selectedWeaponType;
            selectedWeaponType = -1;
            removeStoredWeapon(weapon);
            fireStoredWeapon(weapon, now);
            return;
        }
        if (now < tripleShotUntil) {
            Shot leftPaw = new Shot(playerX - 0.062f, playerY - .038f, -0.00086f);
            leftPaw.vx = -0.00020f;
            leftPaw.playerKind = 2;
            shots.add(leftPaw);
            Shot centrePaw = new Shot(playerX, playerY - .050f, -0.00112f);
            centrePaw.playerKind = 1;
            shots.add(centrePaw);
            Shot rightPaw = new Shot(playerX + 0.062f, playerY - .038f, -0.00086f);
            rightPaw.vx = 0.00020f;
            rightPaw.playerKind = 2;
            shots.add(rightPaw);
        } else if (isOvercharged(now)) {
            int pairId = nextShotPairId++;
            if (nextShotPairId > 100000) nextShotPairId = 1;
            Shot leftPaw = Shot.playerPaired(playerX - 0.017f, playerY - .038f, -0.00086f, pairId);
            leftPaw.pawVisual = true;
            shots.add(leftPaw);
            Shot rightPaw = Shot.playerPaired(playerX + 0.017f, playerY - .038f, -0.00086f, pairId);
            rightPaw.pawVisual = true;
            shots.add(rightPaw);
        } else {
            Shot shot = new Shot(playerX, playerY - .038f, -0.00080f);
            shot.pawVisual = now < rapidFireUntil;
            shots.add(shot);
        }
        playSound(PRIO_FIRE, SND_FIRE);
    }

    private boolean isShieldActive(long now) {
        return now < shieldUntil;
    }

    private boolean isPlayerInvincible(long now) {
        return touchInvincible || isShieldActive(now) || now < goldenFishUntil;
    }

    private void toggleTestInvincibility(long now) {
        if (!testRun) return;
        touchInvincible = !touchInvincible;
        cheatMessage = touchInvincible ? "INVINCIBILITY ON" : "INVINCIBILITY OFF";
        cheatBannerAt = now;
        addPopup(playerX, playerY - .07f, cheatMessage, touchInvincible ? mint : gold);
        playSound(PRIO_LIFE, SND_CHEAT);
        invalidate();
    }

    private boolean isOvercharged(long now) {
        return now < overchargeUntil;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (bossVictoryActive) return true;
        float x = event.getX(), y = event.getY();
        int w = getWidth(), h = getHeight();
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            touchMode = true;
            if (waveSelectorOpen) {
                testMenuTouchDownY = y;
                testMenuTouchMoved = false;
                invalidate();
                return true;
            }
            if (testItemMenuOpen) {
                testMenuTouchDownY = y;
                testMenuTouchMoved = false;
                return true;
            }
            long now = SystemClock.uptimeMillis();
            if (mode == MODE_PLAYING && testRun && testCollectablesEnabled && !paused) {
                for (int item = 0; item < 18; item++) {
                    int col = item / 9;
                    int row = item % 9;
                    float cx = col == 0 ? w * .065f : w * .935f;
                    float cy = h * (.17f + row * .078f);
                    if (Math.abs(x - cx) <= w * .052f && Math.abs(y - cy) <= h * .034f) {
                        activateTestItem(item);
                        invalidate();
                        return true;
                    }
                }
            }
            if (x < w * .16f && y < h * .18f) {
                if (now - lastCornerTap > 1400L) cornerTapCount = 0;
                lastCornerTap = now;
                if (++cornerTapCount >= 5) {
                    cornerTapCount = 0;
                    waveSelectorOpen = true;
                    touchLeft = touchRight = touchFire = false;
                }
                invalidate();
                return true;
            }
            if (mode == MODE_GAME_OVER && testRun && x > w * .80f && y < h * .13f) {
                setupTitleScreen();
                invalidate();
                return true;
            }
            if (mode == MODE_PLAYING && paused) {
                if (testRun) {
                    int row = pauseGridHit(x, y, w, h);
                    if (row >= 0) {
                        pauseCursor = row;
                        if (row == 0) {
                            paused = false;
                        } else if (row == 1) {
                            testItemMenuOpen = true;
                            testItemOptionsOpen = false;
                            testItemSection = 0;
                            testItemOption = 0;
                            testItemScrollOffset = 0;
                            syncTestItemCursor();
                        } else if (row == 2) {
                            paused = false;
                            startRunWithDifficulty(difficulty);
                            testRun = true;
                            wave = selectedTestWave;
                            makeWave(true);
                        } else if (row == 3) {
                            paused = false;
                            finalSequenceStarted = true;
                            if (gameEvents != null) gameEvents.onFinalVideoRequested();
                        } else {
                            paused = false;
                            setupTitleScreen();
                        }
                    } else if (y > h * .86f) {
                        paused = false;
                    }
                } else if (x > w * .20f && x < w * .80f) {
                    if (y > h * .47f && y < h * .57f) {
                        pauseCursor = 0;
                        paused = false;
                    } else if (y >= h * .57f && y < h * .68f) {
                        pauseCursor = 1;
                        paused = false;
                        setupTitleScreen();
                    }
                }
                invalidate();
                return true;
            }
            if (mode == MODE_PLAYING && !paused && testRun && x > w * .80f && y < h * .13f) {
                paused = true;
                pauseCursor = 0;
                left = right = false;
                stopSounds();
                invalidate();
                return true;
            }
            if (mode == MODE_PLAYING && !paused) {
                if (touchMode && handleWeaponStorageTouch(x, y, w, h, now)) {
                    invalidate();
                    return true;
                }
                if (y > h * .68f) {
                    if (x < w * .22f) touchLeft = true;
                    else if (x < w * .43f) touchRight = true;
                    else touchFire = true;
                } else if (x < w * .42f) {
                    touchLeft = true;
                } else if (x > w * .58f) {
                    touchRight = true;
                } else {
                    fire();
                }
                left = touchLeft;
                right = touchRight;
                if (touchFire) fire();
                invalidate();
                return true;
            }
            if (mode == MODE_TITLE) {
                diffCursor = difficulty;
                mode = MODE_DIFFICULTY;
                invalidate();
                return true;
            } else if (mode == MODE_DIFFICULTY) {
                if (x > w * 0.77f && y < h * 0.20f) {
                    mode = MODE_TITLE;
                    invalidate();
                    return true;
                }
                float[] difficultyRows = {0.605f, 0.670f, 0.735f};
                for (int i = 0; i < difficultyRows.length; i++) {
                    float rowY = h * difficultyRows[i];
                    if (Math.abs(y - rowY) <= h * 0.035f
                            && x > w * 0.18f && x < w * 0.82f) {
                        diffCursor = i;
                        invalidate();
                        return true;
                    }
                }
                if (y > h * 0.79f && y < h * 0.91f
                        && x > w * 0.25f && x < w * 0.75f) {
                    startRunWithDifficulty(diffCursor);
                }
                invalidate();
                return true;
            }
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_MOVE && waveSelectorOpen && selectorOptionsOpen) {
            float delta = testMenuTouchDownY - y;
            if (Math.abs(delta) > h * .012f) {
                testMenuTouchMoved = true;
                int maxOffset = testGridMaxOffset(selectorOptionCount(selectorFocus));
                int step = TEST_MENU_COLUMNS * Math.max(1, (int) (Math.abs(delta) / Math.max(1f, h * .20f)));
                if (delta > 0f) selectorScrollOffset = Math.min(maxOffset, selectorScrollOffset + step);
                else selectorScrollOffset = Math.max(0, selectorScrollOffset - step);
                int visible = Math.min(TEST_MENU_VISIBLE, selectorOptionCount(selectorFocus) - selectorScrollOffset);
                selectorOptionIndex = Math.max(selectorScrollOffset,
                        Math.min(selectorOptionIndex, selectorScrollOffset + visible - 1));
                testMenuTouchDownY = y;
                invalidate();
            }
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_MOVE && testItemMenuOpen && testItemOptionsOpen) {
            float delta = testMenuTouchDownY - y;
            if (Math.abs(delta) > h * .012f) {
                testMenuTouchMoved = true;
                int count = testItemOptionCount();
                int maxOffset = testGridMaxOffset(count);
                int step = TEST_MENU_COLUMNS * Math.max(1, (int) (Math.abs(delta) / Math.max(1f, h * .20f)));
                if (delta > 0f) testItemScrollOffset = Math.min(maxOffset, testItemScrollOffset + step);
                else testItemScrollOffset = Math.max(0, testItemScrollOffset - step);
                int visible = Math.min(TEST_MENU_VISIBLE, count - testItemScrollOffset);
                testItemOption = Math.max(testItemScrollOffset,
                        Math.min(testItemOption, testItemScrollOffset + visible - 1));
                syncTestItemCursor();
                testMenuTouchDownY = y;
                invalidate();
            }
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP && waveSelectorOpen) {
            if (!testMenuTouchMoved) handleWaveSelectorTouch(x, y, w, h);
            invalidate();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP && testItemMenuOpen) {
            if (!testMenuTouchMoved) {
                if (x > w * .82f && y < h * .20f) {
                    if (testItemOptionsOpen) {
                        testItemOptionsOpen = false;
                        testItemScrollOffset = 0;
                    } else {
                        testItemMenuOpen = false;
                    }
                } else if (!testItemOptionsOpen) {
                    int section = testGridHit(x, y, w, h, 0, TEST_ITEM_SECTION_NAMES.length);
                    if (section >= 0) {
                        testItemSection = section;
                        testItemOption = 0;
                        testItemScrollOffset = 0;
                        syncTestItemCursor();
                        testItemOptionsOpen = true;
                    }
                } else if (testItemSection == 5
                        && x >= w * .30f && x <= w * .70f
                        && y >= h * .68f && y <= h * .82f) {
                    toggleTestInvincibility(SystemClock.uptimeMillis());
                } else {
                    int selected = testGridHit(x, y, w, h, testItemScrollOffset, testItemOptionCount());
                    if (selected >= 0) {
                        testItemOption = selected;
                        syncTestItemCursor();
                        if (testItemSection == 4) applyTestWavePatternOption(testItemOption);
                        else if (testItemSection != 5) activateTestItem(testItemCursor);
                    }
                }
            }
            invalidate();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            touchLeft = touchRight = touchFire = false;
            left = right = false;
            invalidate();
            return true;
        }
        return true;
    }

    private void drawTestItemStrip(Canvas c, int w, int h) {
        String[] names = {"BONE", "SHIELD", "LIFE", "YARN", "2 LIVES", "HEAT",
                "MEGA", "RAPID", "TRIPLE", "PAW BOMB", "FREEZE", "MAGNET",
                "GOLD SHIELD", "LIGHTNING", "LASER", "GOLD FISH", "SCORE x2", "INFERNO"};
        int[] symbolTypes = {-1, -6, -2, -7, -3,
                POWER_MISSILES, -4, -5, POWER_TRIPLE, POWER_PAW_BOMB,
                POWER_FREEZE, POWER_MAGNET, POWER_GOLD_SHIELD, POWER_LIGHTNING,
                POWER_MEGA_LASER, POWER_GOLDEN_FISH, POWER_SCORE_FRENZY, POWER_INFERNO};
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < names.length; i++) {
            int col = i / 9;
            int row = i % 9;
            float cx = col == 0 ? w * .065f : w * .935f;
            float cy = h * (.17f + row * .078f);
            float halfW = w * .052f;
            float halfH = h * .034f;
            p.setColor(withAlpha(navy, 232));
            c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 8, 8, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f);
            p.setColor(withAlpha(gold, 220));
            c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 8, 8, p);
            p.setStyle(Paint.Style.FILL);

            float iconRadius = Math.min(w, h) * .020f;
            drawTouchCollectableIcon(c, symbolTypes[i], cx, cy - h * .006f, iconRadius, now);
            p.setColor(white);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.max(9f, h * .0115f));
            c.drawText(names[i], cx, cy + h * .027f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawTestBackButton(Canvas c, int w, int h) {
        p.setColor(withAlpha(Color.rgb(25, 55, 100), 220));
        c.drawRoundRect(w * .82f, h * .035f, w * .97f, h * .105f, 9, 9, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(withAlpha(blue, 200));
        c.drawRoundRect(w * .82f, h * .035f, w * .97f, h * .105f, 9, 9, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(white);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * .024f);
        c.drawText(mode == MODE_GAME_OVER ? "OK / BACK" : (paused ? "OK / BACK" : "BACK / PAUSE"), w * .895f, h * .082f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawWaveIntroduction(Canvas c, int w, int h, long now) {
        long elapsed = Math.max(0L, now - levelTransitionAt);
        String text;
        float scale;
        float alpha;
        long countdownStart = WAVE_TITLE_MS + WAVE_COUNTDOWN_GAP_MS;
        long countdownDuration = COUNTDOWN_NUMBER_MS * 3L;
        boolean showingGo = elapsed >= countdownStart + countdownDuration;
        if (elapsed < countdownStart) {
            text = "WAVE " + wave;
            float t = Math.min(1f, elapsed / (float) WAVE_TITLE_MS);
            scale = 0.35f + 1.15f * t;
            alpha = 1f;
        } else if (!showingGo) {
            long countdownElapsed = elapsed - countdownStart;
            int number = 3 - (int) (countdownElapsed / COUNTDOWN_NUMBER_MS);
            number = Math.max(1, Math.min(3, number));
            long within = countdownElapsed % COUNTDOWN_NUMBER_MS;
            float t = Math.min(1f, within / 260f);
            scale = 0.45f + 1.25f * t;
            alpha = within < 750L ? 1f : Math.max(0f, 1f - (within - 750L) / 250f);
            text = String.valueOf(number);
        } else {
            long goElapsed = elapsed - countdownStart - countdownDuration;
            float t = Math.min(1f, goElapsed / 120f);
            scale = 0.65f + 0.55f * t;
            alpha = 1f;
            text = "GO!";
        }

        c.save();
        c.translate(w * 0.5f, h * 0.46f);
        c.scale(scale, scale);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(text.startsWith("WAVE") ? h * 0.105f : h * (text.equals("GO!") ? 0.22f : 0.25f));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(3f, h * 0.008f));
        p.setColor(withAlpha(blue, (int) (210 * alpha)));
        c.drawText(text, 0f, 0f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(gold, (int) (255 * alpha)));
        c.drawText(text, 0f, 0f, p);
        p.setColor(withAlpha(white, (int) (220 * alpha)));
        p.setTextSize(text.startsWith("WAVE") ? h * 0.025f : h * 0.035f);
        c.drawText(text.startsWith("WAVE") ? "GET READY" : (text.equals("GO!") ? "HERE THEY COME!" : ""), 0f, h * 0.075f, p);
        p.setTextAlign(Paint.Align.LEFT);
        c.restore();
    }

    private void drawTouchControls(Canvas c, int w, int h) {
        if (mode != MODE_PLAYING || paused || waveSelectorOpen) return;
        float cy = h * .91f, r = Math.min(w, h) * .065f;
        p.setColor(withAlpha(Color.rgb(90, 135, 205), 125));
        c.drawCircle(w * .12f, cy, r, p);
        c.drawCircle(w * .29f, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setColor(withAlpha(mint, 175));
        c.drawCircle(w * .12f, cy, r, p);
        c.drawCircle(w * .29f, cy, r, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(withAlpha(Color.rgb(205, 85, 95), 165));
        c.drawCircle(w * .86f, cy, r * 1.18f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(withAlpha(gold, 195));
        c.drawCircle(w * .86f, cy, r * 1.18f, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(white);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(r * .78f);
        c.drawText("◀", w * .12f, cy + r * .28f, p);
        c.drawText("▶", w * .29f, cy + r * .28f, p);
        p.setTextSize(r * .48f);
        c.drawText("FIRE", w * .86f, cy + r * .16f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void activateTestItem(int item) {
        float dropX = Math.max(0.12f, Math.min(0.88f, playerX));
        float dropY = 0.14f;
        switch (item) {
            case 0: boneDrops.add(new BoneDrop(dropX, dropY, 200)); break;
            case 1: shieldDrops.add(new ShieldDrop(dropX, dropY)); break;
            case 2: parachuteCats.add(new ParachuteCat(dropX, dropY)); break;
            case 3: powerDrops.add(new PowerDrop(dropX, dropY, -7)); break;
            case 4:
                parachuteCats.add(new ParachuteCat(dropX, dropY));
                parachuteCats.add(new ParachuteCat(dropX, dropY - 0.08f));
                break;
            case 5: powerDrops.add(new PowerDrop(dropX, dropY, POWER_MISSILES)); break;
            case 6: powerDrops.add(new PowerDrop(dropX, dropY, -4)); break;
            case 7: powerDrops.add(new PowerDrop(dropX, dropY, -5)); break;
            case 8: powerDrops.add(new PowerDrop(dropX, dropY, POWER_TRIPLE)); break;
            case 9: powerDrops.add(new PowerDrop(dropX, dropY, POWER_PAW_BOMB)); break;
            case 10: powerDrops.add(new PowerDrop(dropX, dropY, POWER_FREEZE)); break;
            case 11: powerDrops.add(new PowerDrop(dropX, dropY, POWER_MAGNET)); break;
            case 12: powerDrops.add(new PowerDrop(dropX, dropY, POWER_GOLD_SHIELD)); break;
            case 13: powerDrops.add(new PowerDrop(dropX, dropY, POWER_LIGHTNING)); break;
            case 14: powerDrops.add(new PowerDrop(dropX, dropY, POWER_MEGA_LASER)); break;
            case 15: powerDrops.add(new PowerDrop(dropX, dropY, POWER_GOLDEN_FISH)); break;
            case 16: powerDrops.add(new PowerDrop(dropX, dropY, POWER_SCORE_FRENZY)); break;
            case 17: powerDrops.add(new PowerDrop(dropX, dropY, POWER_INFERNO)); break;
        }
        playSound(PRIO_NOTE, SND_BONE_APPEAR);
        invalidate();
    }

    private void keepTestItemSelectionVisible() {
        int selectedRow = testItemOption / TEST_MENU_COLUMNS;
        int firstRow = testItemScrollOffset / TEST_MENU_COLUMNS;
        if (selectedRow < firstRow) testItemScrollOffset = selectedRow * TEST_MENU_COLUMNS;
        else if (selectedRow >= firstRow + 3) testItemScrollOffset = (selectedRow - 2) * TEST_MENU_COLUMNS;
        testItemScrollOffset = Math.max(0, Math.min(testGridMaxOffset(testItemOptionCount()), testItemScrollOffset));
    }

    private void syncTestItemCursor() {
        if (testItemSection == 4) {
            testItemOption = Math.max(0, Math.min(TEST_WAVE_PATTERN_VALUES.length - 1, testItemOption));
            testItemCursor = testItemOption;
        } else if (testItemSection == 5) {
            testItemOption = 0;
            testItemCursor = 0;
        } else if (testItemSection >= 0 && testItemSection < 4) {
            int[] sectionItems = TEST_ITEM_SECTIONS[testItemSection];
            testItemOption = Math.max(0, Math.min(sectionItems.length - 1, testItemOption));
            testItemCursor = sectionItems[testItemOption];
        }
    }

    private int testItemOptionCount() {
        if (testItemSection == 4) return TEST_WAVE_PATTERN_NAMES.length;
        if (testItemSection == 5) return 1;
        return TEST_ITEM_SECTIONS[testItemSection].length;
    }

    private void applyTestWavePatternOption(int option) {
        int safe = Math.max(0, Math.min(TEST_WAVE_PATTERN_VALUES.length - 1, option));
        selectedTestPattern = TEST_WAVE_PATTERN_VALUES[safe];
        if (testRun) {
            if (selectedTestPattern >= 0) {
                waveMoveMode = selectedTestPattern;
            } else if (wave >= 4 && wave % 4 != 0) {
                int[] randomPatterns = {MOVE_ALTERNATING_ROWS, MOVE_SINE_WEAVE, MOVE_ACCORDION,
                        MOVE_DIVE_BOMBERS, MOVE_SWARM, MOVE_PINCER, MOVE_SPIRAL,
                        MOVE_FORMATION_BREAK, MOVE_ZIGZAG, MOVE_SPIRAL_DIVERS};
                waveMoveMode = randomPatterns[random.nextInt(randomPatterns.length)];
            } else {
                waveMoveMode = MOVE_CLASSIC;
            }
            long now = SystemClock.uptimeMillis();
            lastSpecialEnemyMoveAt = now;
            formationBreakUntil = 0L;
            lastDiveAt = now;
            for (Enemy e : enemies) {
                if (!e.isBoss) {
                    e.diving = false;
                    e.x = e.baseX;
                    e.y = e.baseY;
                }
            }
        }
        String name = TEST_WAVE_PATTERN_NAMES[safe];
        addPopup(.5f, .42f, "PATTERN: " + name, gold);
        playSound(PRIO_LIFE, SND_CHEAT);
    }

    private static final int TEST_MENU_COLUMNS = 5;
    private static final int TEST_MENU_VISIBLE = 15;

    private int moveTestGridSelection(int current, int key, int count) {
        int next = current;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && current % TEST_MENU_COLUMNS > 0) next--;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && current % TEST_MENU_COLUMNS < TEST_MENU_COLUMNS - 1
                && current + 1 < count) next++;
        else if (count > TEST_MENU_COLUMNS && key == KeyEvent.KEYCODE_DPAD_UP)
            next = Math.max(0, current - TEST_MENU_COLUMNS);
        else if (count > TEST_MENU_COLUMNS && key == KeyEvent.KEYCODE_DPAD_DOWN)
            next = Math.min(count - 1, current + TEST_MENU_COLUMNS);
        return Math.max(0, Math.min(count - 1, next));
    }

    private int movePauseGridSelection(int current, int key) {
        int columns = 3;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && current % columns > 0) return current - 1;
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT && current % columns < columns - 1 && current + 1 < 5) return current + 1;
        if (key == KeyEvent.KEYCODE_DPAD_UP) return Math.max(0, current - columns);
        if (key == KeyEvent.KEYCODE_DPAD_DOWN) return Math.min(4, current + columns);
        return current;
    }

    private int testGridMaxOffset(int count) {
        int rows = (count + TEST_MENU_COLUMNS - 1) / TEST_MENU_COLUMNS;
        return Math.max(0, rows - 3) * TEST_MENU_COLUMNS;
    }

    private int testGridHit(float x, float y, int w, int h, int offset, int count) {
        float left = w * .11f, top = h * .22f;
        float tileW = w * .14f, tileH = h * .215f;
        float gapX = w * .02f, gapY = h * .02f;
        int col = (int) ((x - left) / (tileW + gapX));
        int row = (int) ((y - top) / (tileH + gapY));
        if (col < 0 || col >= TEST_MENU_COLUMNS || row < 0 || row >= 3) return -1;
        float tileLeft = left + col * (tileW + gapX);
        float tileTop = top + row * (tileH + gapY);
        if (x < tileLeft || x > tileLeft + tileW || y < tileTop || y > tileTop + tileH) return -1;
        int index = offset + row * TEST_MENU_COLUMNS + col;
        return index < count ? index : -1;
    }

    private int pauseGridHit(float x, float y, int w, int h) {
        float tileW = w * .14f, tileH = h * .205f;
        float gapX = w * .025f, gapY = h * .035f;
        float left = w * .265f, top = h * .405f;
        int col = (int) ((x - left) / (tileW + gapX));
        int row = (int) ((y - top) / (tileH + gapY));
        if (col < 0 || col >= 3 || row < 0 || row >= 2) return -1;
        float tileLeft = left + col * (tileW + gapX);
        float tileTop = top + row * (tileH + gapY);
        if (x < tileLeft || x > tileLeft + tileW || y < tileTop || y > tileTop + tileH) return -1;
        int index = row * 3 + col;
        return index < 5 ? index : -1;
    }

    private void drawTestGridTile(Canvas c, int w, int h, int slot, boolean selected, String label) {
        drawTestGridTile(c, w, h, slot, selected, label, -999, SystemClock.uptimeMillis());
    }

    private void drawTestGridTile(Canvas c, int w, int h, int slot, boolean selected,
                                  String label, int iconType, long now) {
        float left = w * .11f, top = h * .22f;
        float tileW = w * .14f, tileH = h * .215f;
        float gapX = w * .02f, gapY = h * .02f;
        int col = slot % TEST_MENU_COLUMNS, row = slot / TEST_MENU_COLUMNS;
        float x = left + col * (tileW + gapX), y = top + row * (tileH + gapY);
        p.setColor(selected ? withAlpha(gold, 95) : withAlpha(Color.rgb(35, 72, 120), 115));
        c.drawRoundRect(x, y, x + tileW, y + tileH, 13f, 13f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(selected ? 4f : 2.2f);
        p.setColor(selected ? gold : withAlpha(blue, 220));
        c.drawRoundRect(x, y, x + tileW, y + tileH, 13f, 13f, p);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(selected ? gold : white);
        p.setTextSize(Math.max(14f, h * .025f));
        String[] explicitLines = label.split("\\n");
        ArrayList<String> lines = new ArrayList<>();
        for (String explicitLine : explicitLines) {
            String[] words = explicitLine.split(" ");
            String line = "";
            for (String word : words) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (candidate.length() > 12 && !line.isEmpty()) {
                    lines.add(line);
                    line = word;
                } else line = candidate;
            }
            if (!line.isEmpty()) lines.add(line);
        }
        if (lines.size() > 3) {
            lines = new ArrayList<>(lines.subList(0, 3));
            String last = lines.get(2);
            if (last.length() > 10) lines.set(2, last.substring(0, 9) + "…");
        }
        float lineGap = h * .027f;
        if (iconType != -999) {
            float iconRadius = Math.min(w, h) * .022f;
            drawTouchCollectableIcon(c, iconType, x + tileW * .5f, y + tileH * .31f,
                    iconRadius, now);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(condensedBold);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(selected ? gold : white);
            p.setTextSize(Math.max(14f, h * .025f));
            float firstY = y + tileH * .73f - (lines.size() - 1) * lineGap * .5f + h * .006f;
            for (int i = 0; i < lines.size(); i++)
                c.drawText(lines.get(i), x + tileW * .5f, firstY + i * lineGap, p);
        } else {
            float firstY = y + tileH * .5f - (lines.size() - 1) * lineGap * .5f + h * .008f;
            for (int i = 0; i < lines.size(); i++)
                c.drawText(lines.get(i), x + tileW * .5f, firstY + i * lineGap, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawPauseTestTile(Canvas c, int w, int h, int index, boolean selected, String label) {
        float tileW = w * .14f, tileH = h * .205f;
        float gapX = w * .025f, gapY = h * .035f;
        float left = w * .265f, top = h * .405f;
        int col = index % 3, row = index / 3;
        float x = left + col * (tileW + gapX), y = top + row * (tileH + gapY);
        p.setColor(selected ? withAlpha(gold, 100) : withAlpha(Color.rgb(35, 72, 120), 120));
        c.drawRoundRect(x, y, x + tileW, y + tileH, 13f, 13f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(selected ? 4f : 2f);
        p.setColor(selected ? gold : blue);
        c.drawRoundRect(x, y, x + tileW, y + tileH, 13f, 13f, p);
        p.setStyle(Paint.Style.FILL); p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(selected ? gold : white);
        p.setTextSize(Math.max(14f, h * .025f));
        String[] lines = label.split("\\n");
        float gap = h * .03f;
        float firstY = y + tileH * .5f - (lines.length - 1) * gap * .5f + h * .008f;
        for (int i = 0; i < lines.length; i++) c.drawText(lines[i], x + tileW * .5f, firstY + i * gap, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private int testItemIconType(int item) {
        switch (item) {
            case 0: return -1; // Bonus bone
            case 1: return -6; // Cat shield
            case 2: return -2; // Extra life
            case 3: return -7; // Yarn overcharge
            case 4: return -3; // Two-life bonus
            case 5: return POWER_MISSILES;
            case 6: return -4; // Mega power shield
            case 7: return -5; // Rapid paws
            case 8: return POWER_TRIPLE;
            case 9: return POWER_PAW_BOMB;
            case 10: return POWER_FREEZE;
            case 11: return POWER_MAGNET;
            case 12: return POWER_GOLD_SHIELD;
            case 13: return POWER_LIGHTNING;
            case 14: return POWER_MEGA_LASER;
            case 15: return POWER_GOLDEN_FISH;
            case 16: return POWER_SCORE_FRENZY;
            case 17: return POWER_INFERNO;
            default: return -999;
        }
    }

    private void drawTestItemMenu(Canvas c, int w, int h) {
        p.setColor(0xEE05091B); c.drawRect(0, 0, w, h, p);
        p.setColor(navy); c.drawRoundRect(w * .08f, h * .06f, w * .92f, h * .94f, 18, 18, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(gold);
        c.drawRoundRect(w * .08f, h * .06f, w * .92f, h * .94f, 18, 18, p); p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(gold); p.setTextSize(h * .038f);
        c.drawText("TEST COLLECTABLES & WEAPONS", w * .5f, h * .12f, p);
        p.setColor(mint); p.setTextSize(h * .018f);
        c.drawText("BACK: PREVIOUS MENU     TOUCH OR USE D-PAD", w * .5f, h * .94f, p);
        drawTestMenuBackButton(c, w, h);
        if (!testItemOptionsOpen) {
            for (int i = 0; i < TEST_ITEM_SECTION_NAMES.length; i++) {
                drawTestGridTile(c, w, h, i, i == testItemSection, TEST_ITEM_SECTION_NAMES[i]);
            }
        } else if (testItemSection == 5) {
            drawCheatInstructions(c, w, h);
        } else {
            p.setColor(white); p.setTextSize(h * .025f);
            c.drawText(TEST_ITEM_SECTION_NAMES[testItemSection], w * .5f, h * .19f, p);
            String[] labels = {"BONUS BONE +200 POINTS", "CAT SHIELD 15 SECONDS", "EXTRA LIFE +1",
                    "YARN OVERCHARGE 12 SECONDS", "LIFE BONUS +2 LIVES", "HEAT-SEEKING MISSILES",
                    "MEGA POWER SHIELD + OVERCHARGE", "RAPID PAWS 10 SECONDS", "TRIPLE PAW 12 SECONDS",
                    "PAW BOMB", "FREEZE PAW 4 SECONDS", "YARN MAGNET 60-90 SECONDS",
                    "GOLDEN PAW SHIELD 8 SECONDS", "LIGHTNING STRIKE", "MEGA LASER 4 SECONDS",
                    "GOLDEN FISH FRENZY 10 SECONDS", "SCORE FRENZY 2X POINTS", "INFERNO FLAME WEAPON"};
            int count = testItemOptionCount();
            int visible = Math.min(TEST_MENU_VISIBLE, count - testItemScrollOffset);
            for (int slot = 0; slot < visible; slot++) {
                int option = testItemScrollOffset + slot;
                String label = testItemSection == 4 ? TEST_WAVE_PATTERN_NAMES[option]
                        : labels[TEST_ITEM_SECTIONS[testItemSection][option]];
                int iconType = testItemSection == 4 ? -999 : testItemIconType(TEST_ITEM_SECTIONS[testItemSection][option]);
                drawTestGridTile(c, w, h, slot, option == testItemOption, label, iconType, SystemClock.uptimeMillis());
            }
            if (count > TEST_MENU_VISIBLE) {
                p.setColor(mint); p.setTextSize(h * .018f);
                c.drawText((testItemScrollOffset + 1) + "-" + (testItemScrollOffset + visible)
                        + " OF " + count + "  -  SWIPE TO SCROLL", w * .5f, h * .91f, p);
            }
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawCheatInstructions(Canvas c, int w, int h) {
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(gold);
        p.setTextSize(Math.max(18f, h * .031f));
        c.drawText("CHEAT CODES", w * .5f, h * .22f, p);
        String[] lines = {
                "EXTRA LIVES  -  UP, UP, UP, UP, LEFT, RIGHT",
                "CAT SHIELD  -  LEFT, LEFT, UP, RIGHT, RIGHT",
                "YARN OVERCHARGE  -  UP, UP, RIGHT, UP"
        };
        float y = h * .38f;
        for (int i = 0; i < lines.length; i++) {
            p.setColor(i == 0 ? gold : white);
            p.setTextSize(Math.max(14f, h * .024f));
            c.drawText(lines[i], w * .5f, y, p);
            y += h * .105f;
        }
        float toggleLeft = w * .31f, toggleRight = w * .69f;
        float toggleTop = h * .69f, toggleBottom = h * .80f;
        p.setColor(withAlpha(touchInvincible ? mint : Color.rgb(45, 65, 95), 105));
        c.drawRoundRect(toggleLeft, toggleTop, toggleRight, toggleBottom, 12f, 12f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(touchInvincible ? mint : gold);
        c.drawRoundRect(toggleLeft, toggleTop, toggleRight, toggleBottom, 12f, 12f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(touchInvincible ? mint : white);
        p.setTextSize(Math.max(16f, h * .027f));
        c.drawText("INVINCIBILITY  " + (touchInvincible ? "ON" : "OFF"),
                w * .5f, h * .758f, p);
        p.setColor(mint);
        p.setTextSize(Math.max(12f, h * .018f));
        c.drawText("SELECT AND PRESS OK  -  OR TAP TO TOGGLE", w * .5f, h * .855f, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawTestMenuBackButton(Canvas c, int w, int h) {
        p.setColor(withAlpha(Color.rgb(25, 55, 100), 225));
        c.drawRoundRect(w * .82f, h * .055f, w * .96f, h * .13f, 9f, 9f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(gold);
        c.drawRoundRect(w * .82f, h * .055f, w * .96f, h * .13f, 9f, 9f, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
        p.setColor(white); p.setTextSize(h * .022f);
        c.drawText("BACK", w * .89f, h * .105f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawMenuScrollButton(Canvas c, int w, int h, float cx, float cy, String direction) {
        p.setColor(withAlpha(blue, 150));
        c.drawRoundRect(cx - w * .043f, cy - h * .027f, cx + w * .043f, cy + h * .027f, 7, 7, p);
        p.setColor(gold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * .025f);
        c.drawText(direction.equals("UP") ? "⬆" : "⬇", cx, cy + h * .009f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void keepSelectorSelectionVisible() {
        int selectedRow = selectorOptionIndex / TEST_MENU_COLUMNS;
        int firstRow = selectorScrollOffset / TEST_MENU_COLUMNS;
        if (selectedRow < firstRow) selectorScrollOffset = selectedRow * TEST_MENU_COLUMNS;
        else if (selectedRow >= firstRow + 3) selectorScrollOffset = (selectedRow - 2) * TEST_MENU_COLUMNS;
        selectorScrollOffset = Math.max(0, Math.min(testGridMaxOffset(selectorOptionCount(selectorFocus)), selectorScrollOffset));
    }

    private int selectorOptionCount(int focus) {
        if (focus == 0) return 20;
        if (focus == 1) return DIFF_LABELS.length;
        if (focus == 2) return 2;
        if (focus == 3) return TEST_WAVE_PATTERN_NAMES.length;
        return 1;
    }

    private int currentWaveSelectorOption(int focus) {
        if (focus == 0) return selectedTestWave - 1;
        if (focus == 1) return selectedTestDifficulty;
        if (focus == 2) return testCollectablesEnabled ? 1 : 0;
        if (focus == 3) {
            for (int i = 0; i < TEST_WAVE_PATTERN_VALUES.length; i++)
                if (TEST_WAVE_PATTERN_VALUES[i] == selectedTestPattern) return i;
            return 0;
        }
        return 0;
    }

    private void applyWaveSelectorOption() {
        if (selectorFocus == 0) selectedTestWave = selectorOptionIndex + 1;
        else if (selectorFocus == 1) selectedTestDifficulty = selectorOptionIndex;
        else if (selectorFocus == 2) testCollectablesEnabled = selectorOptionIndex == 1;
        else if (selectorFocus == 3) selectedTestPattern = TEST_WAVE_PATTERN_VALUES[selectorOptionIndex];
    }

    private String waveSelectorValue(int focus) {
        if (focus == 0) return selectedTestWave == GRAVITY_PHANTOM_WAVE ? "GRAVITY + PHANTOM" : "WAVE " + selectedTestWave;
        if (focus == 1) return DIFF_LABELS[selectedTestDifficulty].toUpperCase();
        if (focus == 2) return testCollectablesEnabled ? "ON" : "OFF";
        if (focus == 3) {
            for (int i = 0; i < TEST_WAVE_PATTERN_VALUES.length; i++)
                if (TEST_WAVE_PATTERN_VALUES[i] == selectedTestPattern) return TEST_WAVE_PATTERN_NAMES[i];
            return TEST_WAVE_PATTERN_NAMES[0];
        }
        return focus == 4 ? "START TEST" : "CANCEL";
    }

    private void drawWaveSelector(Canvas c, int w, int h) {
        p.setColor(withAlpha(Color.BLACK, 235));
        c.drawRoundRect(w * .06f, h * .06f, w * .94f, h * .94f, 18, 18, p);
        p.setColor(gold); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * .045f);
        c.drawText("TEST MODE", w * .5f, h * .14f, p);
        drawTestMenuBackButton(c, w, h);
        if (!selectorOptionsOpen) {
            String[] names = {"WAVE", "DIFFICULTY", "COLLECTABLES\n& WEAPONS", "WAVE PATTERN", "START TEST", "CANCEL"};
            for (int i = 0; i < names.length; i++) {
                String label = names[i];
                if (i < 4) label += "\n" + waveSelectorValue(i);
                drawTestGridTile(c, w, h, i, i == selectorFocus, label);
            }
            p.setColor(mint); p.setTextSize(h * .018f);
            c.drawText("ARROWS: MOVE BETWEEN TILES   OK: OPEN / SELECT   BACK: CLOSE", w * .5f, h * .94f, p);
        } else {
            p.setColor(white); p.setTextSize(h * .025f);
            String heading = selectorFocus == 0 ? "CHOOSE TEST WAVE"
                    : selectorFocus == 1 ? "CHOOSE DIFFICULTY"
                    : selectorFocus == 2 ? "COLLECTABLES & WEAPONS"
                    : "CHOOSE MOVEMENT PATTERN";
            c.drawText(heading, w * .5f, h * .19f, p);
            int count = selectorOptionCount(selectorFocus);
            int visible = Math.min(TEST_MENU_VISIBLE, count - selectorScrollOffset);
            for (int slot = 0; slot < visible; slot++) {
                int i = selectorScrollOffset + slot;
                String label;
                if (selectorFocus == 0) label = (i + 1) == GRAVITY_PHANTOM_WAVE ? "GRAVITY + PHANTOM" : "WAVE " + (i + 1) + ((i + 1) % 4 == 0 ? " BOSS" : "");
                else if (selectorFocus == 1) label = DIFF_LABELS[i].toUpperCase();
                else if (selectorFocus == 2) label = i == 1 ? "ON" : "OFF";
                else label = TEST_WAVE_PATTERN_NAMES[i];
                drawTestGridTile(c, w, h, slot, i == selectorOptionIndex, label);
            }
            if (count > TEST_MENU_VISIBLE) {
                p.setColor(mint); p.setTextSize(h * .018f);
                c.drawText((selectorScrollOffset + 1) + "-" + (selectorScrollOffset + visible)
                        + " OF " + count + "  -  SWIPE TO SCROLL", w * .5f, h * .91f, p);
            }
            p.setColor(mint); p.setTextSize(h * .018f);
            c.drawText("ARROWS: MOVE BETWEEN TILES   OK: CONFIRM   BACK: CHOICES", w * .5f, h * .94f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void handleWaveSelectorTouch(float x, float y, int w, int h) {
        if (x > w * .82f && y < h * .16f) {
            if (selectorOptionsOpen) {
                selectorOptionsOpen = false;
                selectorScrollOffset = 0;
            } else {
                waveSelectorOpen = false;
            }
            return;
        }
        if (!selectorOptionsOpen) {
            int selected = testGridHit(x, y, w, h, 0, 6);
            if (selected < 0) return;
            selectorFocus = selected;
            if (selected <= 3) {
                selectorOptionsOpen = true;
                selectorOptionIndex = currentWaveSelectorOption(selected);
                selectorScrollOffset = 0;
                keepSelectorSelectionVisible();
            } else if (selected == 4) {
                waveSelectorOpen = false;
                startRunWithDifficulty(selectedTestDifficulty);
                testRun = true;
                wave = selectedTestWave;
                makeWave(true);
                score = 0;
                prevBest = highScore;
            } else {
                waveSelectorOpen = false;
            }
        } else {
            if (x > w * .82f && y < h * .20f) {
                selectorOptionsOpen = false;
                selectorScrollOffset = 0;
                return;
            }
            int selected = testGridHit(x, y, w, h, selectorScrollOffset, selectorOptionCount(selectorFocus));
            if (selected >= 0) {
                selectorOptionIndex = selected;
                applyWaveSelectorOption();
                selectorOptionsOpen = false;
                selectorScrollOffset = 0;
            }
        }
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (levelTransition != TRANSITION_SHIP_EXIT) playerY = .88f;

        long now = SystemClock.uptimeMillis();
        if (running) update(now, w, h);

        c.save();
        long shakeElapsed = now - shakeAt;
        if (shakeAt > 0 && shakeElapsed < SHAKE_MS) {
            float k = 1f - (shakeElapsed / (float) SHAKE_MS);
            float amp = shakePower * k * Math.min(w, h) * 0.016f;
            float dx = (float) Math.sin(now * 0.09f) * amp;
            float dy = (float) Math.cos(now * 0.13f) * amp;
            c.translate(dx, dy);
        }

        if (levelTransition != TRANSITION_NONE && transitionBackdropBmp != null) {
            transitionBitmapDst.set(0f, 0f, w, h);
            // Draw the cached transition image without a Paint. This prevents any
            // inherited alpha, colour filter, shader or other Paint state from
            // changing the backdrop while the countdown text animates.
            c.drawBitmap(transitionBackdropBmp, null, transitionBitmapDst, null);
            c.drawColor(0x69000000);
            if (levelTransition == TRANSITION_WAVE_CLEAR_PAUSE
                    || levelTransition == TRANSITION_SHIP_EXIT) {
                if (levelTransition == TRANSITION_SHIP_EXIT) drawShipDepartureEffects(c, w, h, now);
                drawCharlie(c, playerX * w, playerY * h, now);
            }
            if (levelTransition == TRANSITION_WAVE_INTRO) {
                drawWaveIntroduction(c, w, h, now);
            }
            if (waveSelectorOpen) drawWaveSelector(c, w, h);
            if (testItemMenuOpen) drawTestItemMenu(c, w, h);
            c.restore();
            if (running) postInvalidateDelayed(16);
            return;
        }

        c.drawColor(navy);
        drawBackdrop(c, w, h, now);

        if (mode == MODE_TITLE || mode == MODE_DIFFICULTY) {
            drawDemoBackground(c, w, h, now);
            drawLeaderboardBehindMenu(c, w, h, now);
            if (mode == MODE_TITLE) {
                if (!lbZoomActive) drawTitleCard(c, w, h);
            } else {
                drawDifficultyCard(c, w, h);
            }
        } else {
            drawHud(c, w, h, now);
            for (Shield s : shields) drawShield(c, s, w, h);
            for (Enemy e : enemies) drawDog(c, e, w, h, now);
            drawEnemyParticles(c, w, h);
            drawBossDeathBeams(c, w, h, now);
            drawBossSparks(c, w, h, now);
            for (Shot s : shots) drawShot(c, s, w, h, isOvercharged(now) ? mint : gold, false);
            for (Shot s : dogShots) drawShot(c, s, w, h, coral, true);
            if (boneX >= 0) drawTopBone(c, boneX * w, boneY * h, now);
            if (mouseX >= 0) drawBonusMouse(c, mouseX * w, mouseY * h, now);
            for (BoneDrop d : boneDrops) drawBoneDrop(c, d, w, h, now);
            for (ShieldDrop sd : shieldDrops) drawShieldDrop(c, sd, w, h, now);
            for (ParachuteCat pc : parachuteCats) drawParachuteCat(c, pc, w, h, now);
            for (PowerDrop pd : powerDrops) drawPowerDrop(c, pd, w, h, now);
            for (PawBomb bomb : pawBombs) drawPawBomb(c, bomb, w, h, now);
            for (LightningStrike strike : lightningStrikes) drawLightningStrike(c, strike, w, h, now);
            drawInfernoShots(c, w, h, now);
            if (charlieVisible(now) || levelTransition == TRANSITION_SHIP_EXIT) {
                drawCharlie(c, playerX * w, playerY * h, now);
                if (touchInvincible) drawInvincibleAura(c, playerX * w, playerY * h, Math.min(w, h), now);
            }
            drawWeaponStorageHud(c, w, h, now);
            if (now < megaLaserUntil) {
                // Match the third boss laser's fired-beam proportions and layered pulse, in blue.
                float lx = playerX * w;
                float beamTop = h * .10f;
                float beamBottom = playerY * h + h * .035f;
                float pulse = .65f + .35f * (float) Math.sin(now * .035f);
                p.setColor(withAlpha(Color.rgb(65, 145, 255), (int) (105 * pulse)));
                p.setStrokeWidth(Math.max(25f, h * .052f) * (.88f + .12f * pulse));
                c.drawLine(lx, beamTop, lx, beamBottom, p);
                p.setColor(withAlpha(Color.rgb(45, 125, 255), (int) (225 * pulse)));
                p.setStrokeWidth(Math.max(12f, h * .025f) * (.88f + .12f * pulse));
                c.drawLine(lx, beamTop, lx, beamBottom, p);
                p.setColor(withAlpha(white, (int) (245 * pulse)));
                p.setStrokeWidth(Math.max(3f, h * .006f) * (.9f + .1f * pulse));
                c.drawLine(lx, beamTop, lx, beamBottom, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(withAlpha(Color.rgb(100, 195, 255), (int) (220 * pulse)));
                p.setStrokeWidth(Math.max(2f, h * .004f));
                c.drawCircle(lx, beamBottom, h * (.018f + .004f * pulse), p);
                float laserAge = MEGA_LASER_DURATION_MS - (megaLaserUntil - now);
                float ringTravel = (laserAge % 620L) / 620f;
                for (int ring = 0; ring < 3; ring++) {
                    float progress = (ringTravel + ring / 3f) % 1f;
                    float ringY = beamTop + (beamBottom - beamTop) * progress;
                    float ringRadius = h * (.012f + .006f * (1f - progress));
                    p.setColor(withAlpha(ring == 1 ? white : Color.rgb(120, 205, 255), 220));
                    c.drawOval(lx - ringRadius * .72f, ringY - ringRadius,
                            lx + ringRadius * .72f, ringY + ringRadius, p);
                }
                p.setStyle(Paint.Style.FILL);
                drawBossGlow(c, lx, beamTop, h * .038f, gold, 190);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(3f, h * .008f));
                p.setColor(withAlpha(gold, 230));
                c.drawOval(lx - h * .026f, beamTop - h * .012f,
                        lx + h * .026f, beamTop + h * .012f, p);
                drawBeamStarburst(c, lx, beamBottom, h * .040f, now);
                p.setStyle(Paint.Style.FILL);
            }
            if (now < freezeUntil) {
                p.setColor(withAlpha(Color.rgb(100, 200, 255), 35));
                c.drawRect(0, h * .12f, w, h * .78f, p);
            }
            drawBlasts(c, w, h, now);
            drawPopups(c, w, h, now);
            if (bossVictoryActive) drawBossVictoryOverlay(c, w, h, now);
            if (now < lightningFlashUntil) {
                float flashProgress = (lightningFlashUntil - now) / 110f;
                int flashAlpha = (int)(105f * Math.max(0f, Math.min(1f, flashProgress)));
                c.drawColor(withAlpha(Color.rgb(150, 225, 255), flashAlpha));
            }
            if (now < goldenFishUntil || now < goldenFishEndFlashUntil) drawGoldenFishBanner(c, w, h, now);
            if (touchMode) drawTouchControls(c, w, h);
            if (testRun) {
                drawTestBackButton(c, w, h);
                if (testCollectablesEnabled && !paused) drawTestItemStrip(c, w, h);
            }

            if (paused) {
                if (weaponSelectOpen) drawWeaponSelectionOverlay(c, w, h);
                else drawPauseOverlay(c, w, h);
            } else if (mode == MODE_ALL_LIVES_LOST) {
                drawAllLivesLost(c, w, h, now);
            } else if (mode == MODE_PLAYING && cheatBannerAt > 0 && now - cheatBannerAt < CHEAT_BANNER_MS) {
                drawCheatBanner(c, w, h, now - cheatBannerAt);
            } else if (mode == MODE_PLAYING && levelTransition == TRANSITION_NONE
                    && waveBannerAt > 0 && now - waveBannerAt < WAVE_BANNER_MS) {
                drawWaveBanner(c, w, h, now - waveBannerAt);
            } else if (mode == MODE_NAME_ENTRY) {
                drawNameEntryScreen(c, w, h, now);
            } else if (mode == MODE_GAME_OVER) {
                drawGameOver(c, w, h, now);
            }
        }
        if (levelTransition == TRANSITION_WAVE_INTRO) drawWaveIntroduction(c, w, h, now);
        else if (levelTransition == TRANSITION_SHIP_EXIT) {
            // The departing ship is drawn using its animated vertical position.
        }
        if (waveSelectorOpen) drawWaveSelector(c, w, h);
        if (testItemMenuOpen) drawTestItemMenu(c, w, h);
        c.restore();

        if (running) postInvalidateDelayed(16);
    }

    private void drawShipDepartureEffects(Canvas c, int w, int h, long now) {
        float progress = Math.min(1f, Math.max(0f, (now - levelTransitionAt) / (float) SHIP_EXIT_MS));
        float x = playerX * w;
        float y = playerY * h + h * .035f;
        float power = .65f + progress * 1.15f;
        float radius = Math.min(w, h) * (.018f + progress * .018f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(Color.rgb(35, 145, 255), (int)(65 + progress * 75)));
        c.drawCircle(x, y, radius * 2.5f, p);
        p.setColor(withAlpha(Color.rgb(90, 210, 255), (int)(125 + progress * 95)));
        c.drawCircle(x, y, radius * power, p);
        p.setColor(withAlpha(white, (int)(150 + progress * 100)));
        c.drawCircle(x, y, radius * .42f, p);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 5; i++) {
            float side = (i - 2) * radius * .48f;
            float length = radius * (1.8f + progress * 3.0f) * (0.75f + (i % 3) * .12f);
            p.setStrokeWidth(Math.max(2f, radius * .16f));
            p.setColor(withAlpha(i % 2 == 0 ? Color.rgb(100, 210, 255) : gold,
                    (int)(150 * (1f - progress * .25f))));
            c.drawLine(x + side, y + radius * .35f, x + side * 1.35f,
                    y + radius * .35f + length, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void captureTransitionBackground(int w, int h, long now) {
        int bw = Math.max(160, w / 4);
        int bh = Math.max(90, h / 4);
        if (transitionBackdropBmp == null || transitionBackdropBmp.getWidth() != bw
                || transitionBackdropBmp.getHeight() != bh) {
            if (transitionBackdropBmp != null) transitionBackdropBmp.recycle();
            if (transitionBlurBmp != null) transitionBlurBmp.recycle();
            transitionBackdropBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.RGB_565);
            transitionBlurBmp = Bitmap.createBitmap(Math.max(40, bw / 4),
                    Math.max(23, bh / 4), Bitmap.Config.RGB_565);
            transitionBackdropCanvas = new Canvas(transitionBackdropBmp);
            transitionBlurCanvas = new Canvas(transitionBlurBmp);
        }

        Canvas snapshot = transitionBackdropCanvas;
        snapshot.save();
        snapshot.scale(bw / (float) w, bh / (float) h);
        snapshot.drawColor(navy);
        drawBackdrop(snapshot, w, h, now);
        drawHud(snapshot, w, h, now);
        for (Shield shield : shields) drawShield(snapshot, shield, w, h);
        for (Enemy enemy : enemies) drawDog(snapshot, enemy, w, h, now);
        for (Shot shot : shots) drawShot(snapshot, shot, w, h, gold, false);
        for (Shot shot : dogShots) drawShot(snapshot, shot, w, h, coral, true);
        if (boneX >= 0) drawTopBone(snapshot, boneX * w, boneY * h, now);
        if (mouseX >= 0) drawBonusMouse(snapshot, mouseX * w, mouseY * h, now);
        for (BoneDrop drop : boneDrops) drawBoneDrop(snapshot, drop, w, h, now);
        for (ShieldDrop drop : shieldDrops) drawShieldDrop(snapshot, drop, w, h, now);
        for (ParachuteCat cat : parachuteCats) drawParachuteCat(snapshot, cat, w, h, now);
        for (PowerDrop drop : powerDrops) drawPowerDrop(snapshot, drop, w, h, now);
        for (PawBomb bomb : pawBombs) drawPawBomb(snapshot, bomb, w, h, now);
        for (LightningStrike strike : lightningStrikes) drawLightningStrike(snapshot, strike, w, h, now);
        // Keep Charlie out of the cached backdrop: the live ship is drawn separately
        // during its departure, preventing a blurred duplicate during the countdown.
        drawBlasts(snapshot, w, h, now);
        drawPopups(snapshot, w, h, now);
        snapshot.restore();

        // Downsample then upscale once: a cheap cached soft blur for the transition.
        transitionBlurCanvas.drawColor(Color.BLACK, android.graphics.PorterDuff.Mode.CLEAR);
        Paint blurPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        blurPaint.setFilterBitmap(true);
        RectF small = new RectF(0f, 0f, transitionBlurBmp.getWidth(), transitionBlurBmp.getHeight());
        transitionBlurCanvas.drawBitmap(transitionBackdropBmp, null, small, blurPaint);
        transitionBackdropCanvas.drawBitmap(transitionBlurBmp, null,
                new RectF(0f, 0f, bw, bh), blurPaint);
    }

    private void update(long now, int w, int h) {
        if (lastFrame == 0) lastFrame = now;
        float dt = Math.min(40, now - lastFrame);
        lastFrame = now;

        if (paused || finalSequenceStarted) return;
        if (bossVictoryActive) {
            long victoryElapsed = now - bossVictoryStartedAt;
            if (victoryElapsed >= BOSS_SCORE_COUNT_MS && !bossVictoryJackpotPlayed) {
                playSound(PRIO_OVER, SND_SCORE_JACKPOT);
                bossVictoryJackpotPlayed = true;
            }
            if (victoryElapsed >= BOSS_SCORE_COUNT_MS && !bossVictoryScoreAwarded) {
                score += bossVictoryBonus;
                bossVictoryScoreAwarded = true;
                if (!testRun && score > highScore) {
                    highScore = score;
                    if (score > prevBest && prevBest > 0) newRecord = true;
                    prefs.edit().putInt(PREF_HIGH_SCORE, highScore).apply();
                }
            }
            while (bossVictoryBurstStep < 7 && victoryElapsed >= 180L + bossVictoryBurstStep * 270L) {
                float spreadX = (random.nextFloat() - 0.5f) * 0.46f;
                float spreadY = (random.nextFloat() - 0.5f) * 0.22f;
                int burstColour = bossVictoryColour(bossVictoryType, bossVictoryBurstStep);
                addBlast(Math.max(0.10f, Math.min(0.90f, bossVictoryX + spreadX)),
                        Math.max(0.12f, Math.min(0.72f, bossVictoryY + spreadY)),
                        burstColour, true, now);
                if (bossVictoryBurstStep == 3 || bossVictoryBurstStep == 6) {
                    blasts.add(new Blast(bossVictoryX + spreadX, bossVictoryY + spreadY,
                            white, true, now, random.nextFloat() * 6.2832f, true));
                }
                bossVictoryBurstStep++;
            }
            if (victoryElapsed >= BOSS_VICTORY_MS) {
                bossVictoryActive = false;
                beginWaveClearTransition(now, w, h);
            }
            return;
        }
        if (now < hitStopUntil) return;

        if (levelTransition == TRANSITION_POST_SHIP_PAUSE) {
            if (now - levelTransitionAt >= POST_SHIP_PAUSE_MS) {
                beginLevelIntroduction(now);
            }
            return;
        }
        if (levelTransition == TRANSITION_WAVE_INTRO) {
            long elapsed = now - levelTransitionAt;
            long countdownStart = WAVE_TITLE_MS + WAVE_COUNTDOWN_GAP_MS;
            long goAt = countdownStart + COUNTDOWN_NUMBER_MS * 3L;
            if (elapsed >= countdownStart && waveCountdownSoundStep == 0) {
                playSound(PRIO_NOTE, SND_COUNT_2); waveCountdownSoundStep = 1;
            }
            if (elapsed >= countdownStart + COUNTDOWN_NUMBER_MS && waveCountdownSoundStep == 1) {
                playSound(PRIO_NOTE, SND_COUNT_2); waveCountdownSoundStep = 2;
            }
            if (elapsed >= countdownStart + COUNTDOWN_NUMBER_MS * 2L && waveCountdownSoundStep == 2) {
                playSound(PRIO_NOTE, SND_COUNT_2); waveCountdownSoundStep = 3;
            }
            if (elapsed >= goAt && waveCountdownSoundStep == 3) {
                playSound(PRIO_OVER, SND_GO); waveCountdownSoundStep = 4;
            }
            long total = goAt + GO_DISPLAY_MS;
            if (elapsed >= total) {
                levelTransition = TRANSITION_NONE;
                lastFrame = now;
                lastShot = now;
                lastEnemyShot = now;
            }
            return;
        }
        if (levelTransition == TRANSITION_WAVE_CLEAR_PAUSE) {
            if (now - levelTransitionAt >= WAVE_CLEAR_PAUSE_MS) {
                if (wave >= 20 && !testRun) {
                    finalSequenceStarted = true;
                    levelTransition = TRANSITION_NONE;
                    if (gameEvents != null) gameEvents.onFinalVideoRequested();
                } else {
                    levelTransition = TRANSITION_SHIP_EXIT;
                    levelTransitionAt = now;
                    playerY = .88f;
                    playSound(PRIO_LIFE, SND_SHIP_EXIT);
                }
            }
            return;
        }
        if (levelTransition == TRANSITION_SHIP_EXIT) {
            long elapsed = now - levelTransitionAt;
            float progress = Math.min(1f, elapsed / (float) SHIP_EXIT_MS);
            // Accelerate the ship as it leaves the screen.
            float acceleratedProgress = progress * progress;
            playerY = .88f - acceleratedProgress * 1.30f;
            if (elapsed >= SHIP_EXIT_MS) {
                playerX = .5f;
                playerY = .88f;
                left = false;
                right = false;
                if (wave >= 20 && !testRun) {
                    finalSequenceStarted = true;
                    levelTransition = TRANSITION_NONE;
                    if (gameEvents != null) gameEvents.onFinalVideoRequested();
                } else {
                    wave++;
                    makeWave(false);
                    levelTransition = TRANSITION_POST_SHIP_PAUSE;
                    levelTransitionAt = now;
                }
            }
            return;
        }

        if (mode == MODE_TITLE || mode == MODE_DIFFICULTY) {
            updateLeaderboardZoom(now);
            updateDemo(now, dt, w, h);
            return;
        }
        if (mode == MODE_ALL_LIVES_LOST) {
            updatePopups(dt);
            if (now - allLivesLostAt >= ALL_LIVES_LOST_MS) {
                finishRun(now);
            }
            return;
        }
        if (mode != MODE_PLAYING) {
            updatePopups(dt);
            return;
        }

        if (goldenFishUntil > 0L && now >= goldenFishUntil) {
            goldenFishUntil = 0L;
            goldenFishEndFlashUntil = now + 520L;
            addBlast(playerX, playerY, gold, true, now);
            triggerShake(now, .48f);
            addPopup(playerX, playerY - .07f, "FRENZY OVER!", gold);
        }

        if (left) playerX -= dt * .00044f;
        if (right) playerX += dt * .00044f;
        playerX = Math.max(.045f, Math.min(.955f, playerX));

        updateEnemyFormation(now, dt, false);
        updateSpecialEnemyStates(now, dt);
        updateInfernoShots(now, dt);
        updatePawBombs(now, dt);
        updateLightningStrikes(now);
        updateSpecialEnemyActions(now, dt);

        if (isShieldActive(now) && !charlieDown(now)) {
            Iterator<Enemy> sei = enemies.iterator();
            while (sei.hasNext()) {
                Enemy e = sei.next();
                if (isSpecialEnemyAnimating(e)) continue;
                float hitScale = now < goldenFishUntil ? 2f : 1f;
                float hitRx = (e.isBoss ? 0.068f : 0.048f) * hitScale;
                float hitRy = (e.isBoss ? 0.068f : 0.055f) * hitScale;
                if (Math.abs(e.x - playerX) < hitRx && Math.abs(e.y - playerY) < hitRy) {
                    if (e.isBoss) {
                        damageEnemy(e, 1, now);
                        if (e.hp > 0) {
                            e.y = Math.max(0.155f, e.y - 0.14f);
                            addBlast(e.x, e.y, blue, false, now);
                        } else {
                            sei.remove();
                            spawnBossDeathSparks(e, now);
                            int pts = 250 + wave * 40;
                            awardEnemyPoints(pts, now);
                            addBlast(e.x, e.y, blue, true, now);
                            addPopup(e.x, e.y - .015f, "+" + pts, gold);
                        }
                    } else {
                        sei.remove();
                        int pts = e.isBoss ? (250 + wave * 40) : (4 - e.row) * 10 * e.maxHp;
                        awardEnemyPoints(pts, now);
                        addBlast(e.x, e.y, now < goldenFishUntil ? gold : blue, e.isBoss || now < goldenFishUntil, now);
                        addPopup(e.x, e.y - 0.015f, "+" + pts, now < goldenFishUntil ? gold : blue);
                        playSound(PRIO_HIT, SND_BOOM);
                    }
                }
            }
        }

        if (!enemies.isEmpty() && now - lastMarch >= 240 + enemies.size() * 14L) {
            lastMarch = now;
            playSound(PRIO_MARCH, SND_MARCH[marchStep]);
            marchStep = (marchStep + 1) & 3;
        }

        Iterator<Shot> si = shots.iterator();
        while (si.hasNext()) {
            Shot s = si.next();
            if (s.missileStage == 3) {
                Enemy target = nearestEnemy(s.x, s.y);
                if (target != null) {
                    float dxTarget = target.x - s.x, dyTarget = target.y - s.y;
                    float len = Math.max(.0001f, (float) Math.hypot(dxTarget, dyTarget));
                    float speed = .00102f;
                    s.vx += (dxTarget / len * speed - s.vx) * .18f;
                    s.v += (dyTarget / len * speed - s.v) * .18f;
                }
            }
            s.x += s.vx * dt;
            s.y += s.v * dt;

            if (s.ricocheted) {
                if (s.x < 0.04f) {
                    s.x = 0.04f;
                    s.vx = Math.abs(s.vx);
                } else if (s.x > 0.96f) {
                    s.x = 0.96f;
                    s.vx = -Math.abs(s.vx);
                }
                if (s.y < 0.08f || s.y > 0.94f) {
                    si.remove();
                    continue;
                }
            } else if (s.y < 0.08f) {
                si.remove();
                continue;
            }

            if (hitShield(s)) {
                si.remove();
                continue;
            }

            boolean hitBossMissile = false;
            Iterator<Shot> bossMissileIter = dogShots.iterator();
            while (bossMissileIter.hasNext()) {
                Shot ds = bossMissileIter.next();
                if ((ds.missileStage == 1 || ds.missileStage == 5
                        || ds.missileStage == 7)
                        && Math.abs(s.x - ds.x) < 0.036f
                        && Math.abs(s.y - ds.y) < 0.042f) {
                    bossMissileIter.remove();
                    si.remove();
                    triggerMegaExplosion(ds.x, ds.y, now);
                    hitBossMissile = true;
                    break;
                }
            }
            if (hitBossMissile) continue;

            boolean hitBoneDrop = false;
            Iterator<BoneDrop> dropHitIter = boneDrops.iterator();
            while (dropHitIter.hasNext()) {
                BoneDrop d = dropHitIter.next();
                if (Math.abs(s.x - d.x) < 0.034f && Math.abs(s.y - d.y) < 0.036f) {
                    dropHitIter.remove();
                    si.remove();
                    triggerMegaExplosion(d.x, d.y, now);
                    hitBoneDrop = true;
                    break;
                }
            }
            if (hitBoneDrop) continue;

            if (boneX >= 0 && Math.abs(s.x - boneX) < 0.036f && Math.abs(s.y - boneY) < 0.032f) {
                si.remove();
                addBlast(boneX, boneY, gold, false, now);
                dropNormalBonusBoneReward(boneX, boneY, now);
                boneX = -1f;
                lastBone = now;
                continue;
            }

            if (mouseX >= 0 && Math.abs(s.x - mouseX) < 0.038f && Math.abs(s.y - mouseY) < 0.034f) {
                si.remove();
                addBlast(mouseX, mouseY, mint, false, now);
                parachuteCats.add(new ParachuteCat(mouseX, mouseY));
                addPopup(mouseX, mouseY - 0.02f, "PARACHUTE CAT!", mint);
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                mouseX = -1f;
                lastMouse = now;
                continue;
            }

            boolean removeShot = false;
            Iterator<Enemy> ei = enemies.iterator();
            while (ei.hasNext()) {
                Enemy e = ei.next();
                if (isSpecialEnemyAnimating(e)) continue;
                if (e.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(e, now)) continue;
                if (s.ricocheted && e == s.lastHitEnemy) continue;
                float rx = (e.isBoss ? 0.056f : 0.027f) + (s.missileStage == 3 ? .012f : 0f);
                float ry = (e.isBoss ? 0.052f : 0.035f) + (s.missileStage == 3 ? .012f : 0f);
                if (Math.abs(s.x - e.x) < rx && Math.abs(s.y - e.y) < ry) {
                    if (e.specialType == SPECIAL_GRAVITY) {
                        beginGravityFall(e, now);
                        removeShot = true;
                        break;
                    }
                    if (e.specialType == SPECIAL_PHANTOM) {
                        beginPhantomDeath(e, now);
                        removeShot = true;
                        break;
                    }
                    damageEnemy(e, 1, now);
                    e.flashUntil = now + (s.playerKind > 0 ? 210L : 130L);
                    if (s.playerKind > 0) {
                        addBlast(e.x, e.y, s.playerKind == 1 ? white : gold, s.playerKind == 1, now);
                        if (s.playerKind == 1) triggerShake(now, .12f);
                    }
                    if (e.hp <= 0) {
                        ei.remove();
                        if (e.isBoss) spawnBossDeathSparks(e, now);
                        int pts = e.isBoss ? (250 + wave * 40) : (4 - e.row) * 10 * e.maxHp;
                        awardEnemyPoints(pts, now);
                        int blastCol = (e.isBoss || now < goldenFishUntil) ? gold : rowColours[e.row];
                        addBlast(e.x, e.y, blastCol, e.isBoss || now < goldenFishUntil, now);
                        if (e.maxHp > 1) {
                            addBlast(e.x, e.y, white, true, now);
                            triggerShake(now, .18f);
                        }
                        if (now < goldenFishUntil) triggerShake(now, .22f);
                        addPopup(e.x, e.y - 0.015f, (e.isBoss ? "ALPHA HOUND! +" : "+") + pts, blastCol);
                        if (e.isBoss) {
                            triggerShake(now, 1.35f);
                            hitStopUntil = now + HIT_STOP_MS;
                            blasts.add(new Blast(e.x, e.y, white, false, now, random.nextFloat() * 6.2832f, false, true));
                            playSound(PRIO_HIT, SND_MEGA_BOOM);
                        } else {
                            playSound(PRIO_HIT, SND_BOOM);
                        }
                    } else {
                        if (e.isBoss) {
                            hitStopUntil = now + 38L;
                        }
                        playSound(PRIO_NOTE, SND_ARMOR);
                    }

                    if (s.missileStage == 3) {
                        addBlast(e.x, e.y, gold, true, now);
                        triggerShake(now, .48f);
                        Iterator<Enemy> splash = enemies.iterator();
                        while (splash.hasNext()) {
                            Enemy nearby = splash.next();
                            if (nearby != e && !isSpecialEnemyAnimating(nearby)
                                    && !(nearby.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(nearby, now))
                                    && Math.abs(nearby.x - e.x) < .105f && Math.abs(nearby.y - e.y) < .10f) {
                                if (nearby.specialType == SPECIAL_GRAVITY) {
                                    beginGravityFall(nearby, now);
                                    continue;
                                }
                                if (nearby.specialType == SPECIAL_PHANTOM) {
                                    beginPhantomDeath(nearby, now);
                                    continue;
                                }
                                damageEnemy(nearby, 1, now);
                                nearby.flashUntil = now + 180L;
                                if (nearby.hp <= 0) {
                                    if (nearby.isBoss) spawnBossDeathSparks(nearby, now);
                                    awardEnemyPoints(nearby.isBoss ? 250 + wave * 40 : (4 - nearby.row) * 10 * nearby.maxHp, now);
                                    addBlast(nearby.x, nearby.y, gold, true, now);
                                    splash.remove();
                                }
                            }
                        }
                    }

                    if (s.missileStage != 3 && !s.ricocheted && s.pairId > 0 && !ricochetedPairIds.contains(s.pairId)) {
                        ricochetedPairIds.add(s.pairId);
                        if (ricochetedPairIds.size() > 64) {
                            ricochetedPairIds.remove(0);
                        }
                        s.ricocheted = true;
                        s.lastHitEnemy = e;
                        double angle = random.nextDouble() * Math.PI * 2.0;
                        float speed = 0.00095f;
                        s.vx = (float) Math.cos(angle) * speed;
                        s.v = (float) Math.sin(angle) * speed;
                        addBlast(s.x, s.y, mint, false, now);
                        removeShot = false;
                    } else {
                        removeShot = true;
                    }
                    break;
                }
            }
            if (removeShot) {
                si.remove();
                continue;
            }
        }

        if (now < goldenFishUntil && now >= nextGoldenShotAt && !charlieDown(now)) {
            nextGoldenShotAt = now + 105L;
            Shot goldLeft = new Shot(playerX - .022f, playerY - .045f, -.00108f);
            goldLeft.playerKind = 3;
            shots.add(goldLeft);
            Shot goldCentre = new Shot(playerX, playerY - .052f, -.00118f);
            goldCentre.playerKind = 3;
            shots.add(goldCentre);
            Shot goldRight = new Shot(playerX + .022f, playerY - .045f, -.00108f);
            goldRight.playerKind = 3;
            shots.add(goldRight);
        }
        if (now < megaLaserUntil && now >= nextLaserTickAt) {
            nextLaserTickAt = now + 260L;
            hitBonusBoneAt(playerX, BONE_TOP_Y, .075f, .95f, now);
            hitBonusMouseAt(playerX, MOUSE_TOP_Y, .075f, .95f, now);
            Iterator<Enemy> laserHits = enemies.iterator();
            while (laserHits.hasNext()) {
                Enemy target = laserHits.next();
                if (isSpecialEnemyAnimating(target)) continue;
                if (target.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(target, now)) continue;
                if (Math.abs(target.x - playerX) < .075f) {
                    if (target.specialType == SPECIAL_GRAVITY) {
                        beginGravityFall(target, now);
                        continue;
                    }
                    if (target.specialType == SPECIAL_PHANTOM) {
                        beginPhantomDeath(target, now);
                        continue;
                    }
                    damageEnemy(target, target.isBoss ? 1 : target.hp, now);
                    target.flashUntil = now + 160L;
                    if (target.hp <= 0) {
                        if (target.isBoss) spawnBossDeathSparks(target, now);
                        int pts = target.isBoss ? 250 + wave * 40 : (4 - target.row) * 10 * target.maxHp;
                        awardEnemyPoints(pts, now);
                        addBlast(target.x, target.y, gold, target.isBoss, now);
                        laserHits.remove();
                    }
                }
            }
        }

        if (now >= freezeUntil) for (Enemy e : enemies) {
            if (e.isBoss && e.bossType == BOSS_ROTTWEILER) {
                updateRottweilerShoulderSlam(e, now);
            }
            if (e.isBoss && !(e.bossType == BOSS_DOBERMAN
                    && (e.bossBeamCharging || now < e.bossBeamUntil))
                    && now >= e.nextBossFireAt) {
                long baseBossCd = Math.max(1750L, (long) ((2700L - wave * 25L) * diffFireIntervalMult()));
                float health = e.hp / (float) Math.max(1, e.maxHp);
                if (health < .34f) baseBossCd = (long) (baseBossCd * .68f);
                else if (health < .67f) baseBossCd = (long) (baseBossCd * .82f);
                e.nextBossFireAt = now + baseBossCd + random.nextInt(450);
                e.lastBossFireAt = now;
                if (e.bossType == BOSS_DOBERMAN) {
                    e.bossAttackMode = (e.bossAttackSequence++ % 2 == 0) ? 1 : 2;
                    e.bossAttackShotsLeft = e.bossAttackMode == 1 ? 14 : 8;
                    e.bossAttackIndex = 0;
                    e.bossAttackNextAt = now;
                } else if (e.bossType == BOSS_BULLDOG) {
                    // Four missiles leave four different cannon barrels in sequence.
                    // Some bursts pair two barrels for a heavier, less predictable attack.
                    e.bulldogMissilesLeft = 4;
                    e.bulldogTurretIndex = e.bulldogVolleySequence % 4;
                    e.bulldogNextMissileAt = now;
                    e.bulldogVolleySequence++;
                } else {
                    dogShots.add(Shot.bossMissile(e.x, e.y + 0.048f, 0f, enemyShotSpeed * 0.92f, 1));
                }
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
            }
            if (e.isBoss && e.bossType == BOSS_BULLDOG
                    && e.bulldogMissilesLeft > 0 && now >= e.bulldogNextMissileAt) {
                int launchCount = e.bulldogMissilesLeft >= 2 && random.nextFloat() < .24f ? 2 : 1;
                launchCount = Math.min(launchCount, e.bulldogMissilesLeft);
                for (int launch = 0; launch < launchCount; launch++) {
                    fireBulldogMissile(e, now);
                    e.bulldogMissilesLeft--;
                    e.bulldogTurretIndex = (e.bulldogTurretIndex + 1) & 3;
                }
                e.bulldogNextMissileAt = now + (launchCount == 2 ? 360L : 235L);
                e.lastBossFireAt = now;
                triggerShake(now, launchCount == 2 ? .48f : .34f);
                playSound(PRIO_HIT, SND_ARMOR);
            }
        }

        if (now >= freezeUntil && now - lastEnemyShot > enemyFireInterval && !enemies.isEmpty()) {
            ArrayList<Enemy> regulars = new ArrayList<>();
            for (Enemy e : enemies) {
                if (!e.isBoss && !isSpecialEnemyAnimating(e)) regulars.add(e);
            }
            if (!regulars.isEmpty()) {
                boolean boostedVolley = waveMoveMode == MOVE_SPIRAL || waveMoveMode == MOVE_ACCORDION;
                int volley = boostedVolley ? (random.nextFloat() < 0.6f ? 3 : 2) : 1;
                for (int v = 0; v < volley && !regulars.isEmpty(); v++) {
                    Enemy e = regulars.remove(random.nextInt(regulars.size()));
                    dogShots.add(new Shot(e.x, e.y + .03f, enemyShotSpeed));
                }
            }
            lastEnemyShot = now;
        }

        ArrayList<Shot> splitSpawns = new ArrayList<>();
        Iterator<Shot> di = dogShots.iterator();
        while (di.hasNext()) {
            Shot s = di.next();
            s.x += s.vx * dt;
            s.y += s.v * dt;
            if (s.missileStage == 7 && now - s.lastTrailAt >= 45L) {
                s.lastTrailAt = now;
                addEnemyParticle(s.x, s.y, (random.nextFloat() - .5f) * .000045f,
                        .000025f, 360f, .0055f,
                        random.nextBoolean() ? Color.rgb(255, 155, 55) : gold);
                if (random.nextInt(3) == 0) {
                    addEnemyParticle(s.x, s.y, (random.nextFloat() - .5f) * .000025f,
                            .000035f, 300f, .0035f, Color.rgb(185, 190, 200));
                }
            }
            if (s.missileStage == 7 && hitShield(s)) {
                addBlast(s.x, s.y, gold, false, now);
                spawnBossSparks(s.x, s.y, 8, now, gold);
                di.remove();
                continue;
            }
            if (s.missileStage == 7
                    && Math.hypot(s.x - s.targetX, s.y - s.targetY) < .020f) {
                addBlast(s.targetX, s.targetY, coral, true, now);
                triggerShake(now, .24f);
                spawnBossSparks(s.targetX, s.targetY, 20, now, gold);
                if (Math.abs(playerX - s.targetX) < .045f
                        && Math.abs(playerY - s.targetY) < .050f
                        && !isPlayerInvincible(now) && now - hitAt >= CHARLIE_HIT_MS) {
                    loseLife(now);
                }
                di.remove();
                continue;
            }

            if (s.missileStage == 1 && s.y >= 0.36f) {
                addBlast(s.x, s.y, gold, false, now);
                playSound(PRIO_NOTE, SND_ARMOR);
                float splitVy = s.v * 1.12f;
                float splitVx = splitVy * 0.54f;
                splitSpawns.add(Shot.bossMissile(s.x - 0.012f, s.y, -splitVx, splitVy, 2));
                splitSpawns.add(Shot.bossMissile(s.x + 0.012f, s.y, splitVx, splitVy, 2));
                di.remove();
                continue;
            }

            if (s.y > .96f || s.x < 0.02f || s.x > 0.98f) {
                di.remove();
                continue;
            }
            if (hitShield(s)) {
                di.remove();
                continue;
            }
            if (now < reflectUntil && Math.abs(s.x - playerX) < .10f && Math.abs(s.y - playerY) < .12f) {
                Shot reflected = new Shot(s.x, s.y - .02f, -.00105f);
                shots.add(reflected);
                addBlast(s.x, s.y, gold, false, now);
                di.remove();
                continue;
            }
            float hitRx = s.missileStage == 7 ? .040f
                    : s.missileStage == 6 ? .024f
                    : (s.missileStage == 1) ? 0.042f : 0.034f;
            float hitRy = s.missileStage == 7 ? .040f
                    : s.missileStage == 6 ? .024f
                    : (s.missileStage == 1) ? 0.042f : 0.034f;
            if (now < goldenFishUntil) {
                hitRx *= 2f;
                hitRy *= 2f;
            }
            if (Math.abs(s.x - playerX) < hitRx && Math.abs(s.y - playerY) < hitRy) {
                di.remove();
                if (s.missileStage == 7) {
                    addBlast(s.x, s.y, coral, true, now);
                    triggerShake(now, .30f);
                    spawnBossSparks(s.x, s.y, 14, now, gold);
                } else if (s.missileStage == 6) {
                    addBlast(s.x, s.y, gold, false, now);
                    spawnBossSparks(s.x, s.y, 7, now, coral);
                }
                if (!isPlayerInvincible(now) && now - hitAt >= CHARLIE_HIT_MS) loseLife(now);
            }
        }
        dogShots.addAll(splitSpawns);

        if (boneX < 0 && boneDrops.isEmpty() && shieldDrops.isEmpty() && now - lastBone > 8500L) {
            boneDir = random.nextBoolean() ? 1f : -1f;
            boneX = (boneDir > 0) ? -0.05f : 1.05f;
            bonePhase = random.nextFloat() * 6.2832f;
            boneSpeed = Math.min(0.00038f, 0.00021f + wave * 0.000018f);
            boneValue = 150 + Math.min(350, wave * 50);
            lastBone = now;
            playSound(PRIO_NOTE, SND_BONE_APPEAR);
        }
        if (boneX >= 0) {
            boneX += boneDir * boneSpeed * dt;
            boneY = BONE_TOP_Y + (float) Math.sin(now * 0.0075f + bonePhase) * 0.022f;
            if ((boneDir > 0 && boneX > 1.06f) || (boneDir < 0 && boneX < -0.06f)) {
                boneX = -1f;
                lastBone = now;
            }
        }

        if (mouseX < 0 && parachuteCats.isEmpty()) {
            if (!spawnedInitialMouse && now - waveBannerAt > 2400L) {
                spawnBonusMouse(now);
                spawnedInitialMouse = true;
            } else if (spawnedInitialMouse && now - lastMouse > 28000L && random.nextFloat() < 0.025f) {
                spawnBonusMouse(now);
            }
        }
        if (mouseX >= 0) {
            mouseX += mouseDir * mouseSpeed * dt;
            mouseY = MOUSE_TOP_Y + (float) Math.sin(now * 0.011f + mousePhase) * 0.018f;
            if ((mouseDir > 0 && mouseX > 1.06f) || (mouseDir < 0 && mouseX < -0.06f)) {
                mouseX = -1f;
                lastMouse = now;
            }
        }

        Iterator<BoneDrop> bi = boneDrops.iterator();
        while (bi.hasNext()) {
            BoneDrop d = bi.next();
            d.vy = Math.min(0.00056f, d.vy + 0.00000055f * dt);
            d.y += d.vy * dt;
            d.x += (float) Math.sin(now * 0.008f + d.seed) * 0.00014f * dt;
            if (now < magnetUntil) {
                float dxMag = playerX - d.x;
                float dyMag = playerY - d.y;
                d.x += Math.signum(dxMag) * Math.min(Math.abs(dxMag), .00042f * dt);
                d.y += Math.signum(dyMag) * Math.min(Math.abs(dyMag), .00008f * dt);
            }
            d.x = Math.max(0.06f, Math.min(0.94f, d.x));

            float sz = Math.min(w, h) * 0.033f;
            float catchScale = now < goldenFishUntil ? 2f : 1f;
            if (!charlieDown(now)
                    && Math.abs(d.x - playerX) * w < sz * 1.9f * catchScale
                    && Math.abs(d.y - playerY) < 0.055f * catchScale) {
                score += d.points * (now < scoreFrenzyUntil ? 2 : 1);
                if (isShieldActive(now)) {
                    overchargeUntil = now + OVERCHARGE_DURATION_MS;
                    addPopup(playerX, playerY - 0.065f, "+" + d.points + " & BOWTIE OVERCHARGE!", mint);
                } else {
                    addPopup(playerX, playerY - 0.055f, "+" + d.points + "!", mint);
                }
                addBlast(d.x, d.y, mint, false, now);
                playSound(PRIO_HIT, SND_BONE);
                bi.remove();
                continue;
            }
            if (d.y > 0.96f) {
                addPopup(d.x, 0.92f, "MISSED!", coral);
                bi.remove();
            }
        }

        Iterator<ShieldDrop> sdi = shieldDrops.iterator();
        while (sdi.hasNext()) {
            ShieldDrop sd = sdi.next();
            sd.y += sd.vy * dt;
            sd.x += (float) Math.sin(now * 0.007f + sd.seed) * 0.00012f * dt;
            if (now < magnetUntil) {
                float dxMag = playerX - sd.x;
                float dyMag = playerY - sd.y;
                sd.x += Math.signum(dxMag) * Math.min(Math.abs(dxMag), .00042f * dt);
                sd.y += Math.signum(dyMag) * Math.min(Math.abs(dyMag), .00008f * dt);
            }
            sd.x = Math.max(0.06f, Math.min(0.94f, sd.x));

            float sz = Math.min(w, h) * 0.033f;
            float catchScale = now < goldenFishUntil ? 2f : 1f;
            if (!charlieDown(now)
                    && Math.abs(sd.x - playerX) * w < sz * 1.9f * catchScale
                    && Math.abs(sd.y - playerY) < 0.055f * catchScale) {
                boolean wasShielded = isShieldActive(now);
                boolean wasGoldShield = now < goldShieldUntil;
                shieldUntil = now + SHIELD_DURATION_MS;
                goldShieldUntil = wasGoldShield ? shieldUntil : 0L;
                if (wasShielded) {
                    overchargeUntil = now + OVERCHARGE_DURATION_MS;
                    addPopup(playerX, playerY - 0.065f, "BOWTIE OVERCHARGE!", mint);
                } else {
                    addPopup(playerX, playerY - 0.055f, "GOLD SHIELD 15S!", gold);
                }
                addBlast(sd.x, sd.y, gold, false, now);
                playSound(PRIO_NOTE, SND_SHIELD);
                sdi.remove();
                continue;
            }
            if (sd.y > 0.96f) {
                sdi.remove();
            }
        }

        Iterator<PowerDrop> pdi = powerDrops.iterator();
        while (pdi.hasNext()) {
            PowerDrop pd = pdi.next();
            pd.y += pd.vy * dt;
            pd.x += (float) Math.sin(now * .008f + pd.seed) * .00012f * dt;
            if (now < magnetUntil) {
                float dxMag = playerX - pd.x;
                float dyMag = playerY - pd.y;
                pd.x += Math.signum(dxMag) * Math.min(Math.abs(dxMag), .00042f * dt);
                pd.y += Math.signum(dyMag) * Math.min(Math.abs(dyMag), .00008f * dt);
            }
            pd.x = Math.max(.045f, Math.min(.955f, pd.x));
            float catchScale = now < goldenFishUntil ? 2f : 1f;
            if (!charlieDown(now) && Math.abs(pd.x - playerX) < .055f * catchScale && Math.abs(pd.y - playerY) < .065f * catchScale) {
                activatePower(pd.type, now);
                addBlast(pd.x, pd.y, pd.type == POWER_GOLDEN_FISH ? gold
                        : pd.type == POWER_INFERNO ? Color.rgb(255, 135, 45) : mint, false, now);
                pdi.remove();
                continue;
            }
            if (pd.y > .96f) pdi.remove();
        }

        Iterator<ParachuteCat> pci = parachuteCats.iterator();
        while (pci.hasNext()) {
            ParachuteCat pc = pci.next();
            pc.y += pc.vy * dt;
            if (now < magnetUntil) {
                float dxMag = playerX - pc.x;
                float dyMag = playerY - pc.y;
                pc.x += Math.signum(dxMag) * Math.min(Math.abs(dxMag), .00042f * dt);
                pc.y += Math.signum(dyMag) * Math.min(Math.abs(dyMag), .00008f * dt);
            }
            float breeze = (float) Math.sin(now * 0.0032f + pc.seed) * 0.00018f
                    + (float) Math.cos(now * 0.0075f + pc.seed * 0.5f) * 0.00009f;
            pc.x = Math.max(0.06f, Math.min(0.94f, pc.x + breeze * dt));

            float sz = Math.min(w, h) * 0.033f;
            float catchScale = now < goldenFishUntil ? 2f : 1f;
            if (!charlieDown(now)
                    && Math.abs(pc.x - playerX) * w < sz * 2.0f * catchScale
                    && Math.abs(pc.y - playerY) < 0.06f * catchScale) {
                lives++;
                addPopup(playerX, playerY - 0.06f, "+1 LIFE", mint);
                addBlast(pc.x, pc.y, mint, false, now);
                playSound(PRIO_NOTE, SND_BONE);
                pci.remove();
                continue;
            }
            if (pc.y > 0.96f) {
                pci.remove();
            }
        }

        updatePopups(dt);
        if (now > comboUntil) killStreak = 0;

        Iterator<Enemy> diveHitIter = enemies.iterator();
        while (diveHitIter.hasNext()) {
            Enemy e = diveHitIter.next();
            if (isSpecialEnemyAnimating(e) || !e.diving) continue;
            float playerHitScale = now < goldenFishUntil ? 2f : 1f;
            if (Math.abs(e.x - playerX) < 0.044f * playerHitScale && Math.abs(e.y - playerY) < 0.048f * playerHitScale) {
                e.diving = false;
                if (now < goldenFishUntil) {
                    int pts = e.isBoss ? 250 + wave * 40 : (4 - e.row) * 10 * e.maxHp;
                    awardEnemyPoints(pts, now);
                    addBlast(e.x, e.y, gold, true, now);
                    triggerShake(now, .35f);
                    diveHitIter.remove();
                } else {
                    e.x = e.baseX;
                    e.y = e.baseY;
                    e.rowDir = formationDir;
                    if (!isPlayerInvincible(now) && now - hitAt >= CHARLIE_HIT_MS) loseLife(now);
                }
                break;
            }
        }

        for (Enemy e : enemies) {
            if (isSpecialEnemyAnimating(e)) continue;
            if (!e.diving && e.y > .81f && now < goldenFishUntil) {
                e.y = 0.24f;
                e.baseY = 0.24f;
            } else if (!e.diving && e.y > .81f && now >= goldenFishUntil) {
                if (isPlayerInvincible(now)) {
                    e.y = 0.24f;
                    e.baseY = 0.24f;
                } else {
                    lives = 0;
                    charlieGone = true;
                    addBlast(playerX, playerY, 0, true, now);
                    triggerShake(now, 1.2f);
                    finishRun(now);
                    break;
                }
            }
        }

        // Ordinary enemies are cleared first. Only then do the queued bosses enter.
        // Once every boss is defeated, run the dedicated victory sequence before the
        // normal ship-departure and next-wave countdown.
        if (mode == MODE_PLAYING && enemies.isEmpty()
                && levelTransition == TRANSITION_NONE && !bossVictoryActive) {
            if (!pendingBosses.isEmpty()) {
                enemies.addAll(pendingBosses);
                pendingBosses.clear();
                bossEncounterActive = true;
                bossEntryAt = now;
                shots.clear(); dogShots.clear(); infernoShots.clear();
                int bossIndex = 0;
                for (Enemy boss : enemies) {
                    if (boss.isBoss) {
                        lastBossX = boss.x; lastBossY = boss.y;
                        bossVictoryType = boss.bossType;
                        boss.nextBossFireAt = now + 900L + bossIndex * 550L;
                        if (boss.bossType == BOSS_DOBERMAN) {
                            boss.nextBossBeamAt = now + 5200L + random.nextInt(1800);
                            boss.nextBossTeleportAt = now + 5200L + random.nextInt(1200);
                        }
                        bossIndex++;
                    }
                }
                addPopup(0.5f, 0.31f, "BOSS INCOMING!", gold);
                playSound(PRIO_OVER, SND_MEGA_BOOM);
            } else if (bossEncounterActive) {
                beginBossVictory(now);
            } else {
                beginWaveClearTransition(now, w, h);
            }
        }

        if (!testRun && score > highScore) {
            highScore = score;
            if (score > prevBest && prevBest > 0) newRecord = true;
            prefs.edit().putInt(PREF_HIGH_SCORE, highScore).apply();
        }
    }

    private void beginWaveClearTransition(long now, int w, int h) {
        captureTransitionBackground(w, h, now);
        levelTransition = TRANSITION_WAVE_CLEAR_PAUSE;
        levelTransitionAt = now;
        left = false; right = false;
        shots.clear(); dogShots.clear(); infernoShots.clear();
        powerDrops.clear(); parachuteCats.clear(); boneDrops.clear(); shieldDrops.clear();
    }

    private void beginBossVictory(long now) {
        bossEncounterActive = false;
        bossVictoryActive = true;
        bossVictoryStartedAt = now;
        bossVictoryBonus = Math.max(1, bossEncounterNumber) * 2000;
        bossVictoryX = lastBossX;
        bossVictoryY = lastBossY;
        bossVictoryBurstStep = 0;
        bossVictoryJackpotPlayed = false;
        bossVictoryScoreAwarded = false;
        left = false; right = false;
        shots.clear(); dogShots.clear(); infernoShots.clear();
        powerDrops.clear(); parachuteCats.clear(); boneDrops.clear(); shieldDrops.clear();

        int mainColour = bossVictoryColour(bossVictoryType, 0);
        addBlast(bossVictoryX, bossVictoryY, mainColour, true, now);
        addBlast(bossVictoryX - .055f, bossVictoryY + .025f, white, true, now);
        addBlast(bossVictoryX + .055f, bossVictoryY - .018f, mainColour, true, now);
        blasts.add(new Blast(bossVictoryX, bossVictoryY, white, true, now,
                random.nextFloat() * 6.2832f, true));
        triggerShake(now, 1.15f);
        playSound(PRIO_OVER, SND_SCORE_TALLY);
    }

    private int bossVictoryColour(int type, int step) {
        if (type == BOSS_BULLDOG) {
            return step % 2 == 0 ? Color.rgb(65, 220, 255) : Color.rgb(180, 250, 255);
        }
        if (type == BOSS_DOBERMAN) {
            return step % 2 == 0 ? Color.rgb(255, 35, 105) : Color.rgb(255, 145, 185);
        }
        return step % 2 == 0 ? Color.rgb(255, 155, 45) : Color.rgb(255, 220, 95);
    }

    private String formatBossScore(int value) {
        String digits = Integer.toString(Math.max(0, value));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append(',');
            out.append(digits.charAt(i));
        }
        return out.toString();
    }

    /** Uses the same random shield/power/points reward as a normal shot hitting the flying bone. */
    private void dropNormalBonusBoneReward(float x, float y, long now) {
        float roll = random.nextFloat();
        float specialPowerDropLimit = difficulty == DIFF_EASY ? 0.88f
                : difficulty == DIFF_MEDIUM ? 0.93f : 0.97f;
        if (roll < 0.18f) {
            shieldDrops.add(new ShieldDrop(x, y));
            addPopup(x, y - 0.02f, "SHIELD DROP!", gold);
        } else if (roll < specialPowerDropLimit) {
            int power;
            if (random.nextInt(50) == 0) power = POWER_GOLDEN_FISH;
            else {
                int powerRoll = random.nextInt(10);
                power = powerRoll == 9 ? POWER_INFERNO : powerRoll;
            }
            powerDrops.add(new PowerDrop(x, y, power));
            addPopup(x, y - 0.02f, powerName(power) + "!",
                    power == POWER_GOLDEN_FISH ? gold : mint);
        } else {
            boneDrops.add(new BoneDrop(x, y, boneValue));
            addPopup(x, y - 0.02f, "CATCH +" + boneValue + "!", gold);
        }
        playSound(PRIO_HIT, SND_BONE_HIT);
    }

    private void spawnBonusMouse(long now) {
        mouseDir = random.nextBoolean() ? 1f : -1f;
        mouseX = (mouseDir > 0) ? -0.05f : 1.05f;
        mousePhase = random.nextFloat() * 6.2832f;
        mouseSpeed = 0.00024f;
        lastMouse = now;
        playSound(PRIO_NOTE, SND_BONE_APPEAR);
    }

    private void updatePawBombs(long now, float dt) {
        Iterator<PawBomb> it = pawBombs.iterator();
        while (it.hasNext()) {
            PawBomb bomb = it.next();
            if (!bomb.armed) {
                bomb.y -= .00062f * dt;
                if (bomb.y <= .47f) {
                    bomb.y = .47f;
                    bomb.armed = true;
                    bomb.detonatesAt = now + 3000L;
                    addPopup(bomb.x, bomb.y - .035f, "3... 2... 1...", gold);
                }
            } else if (now >= bomb.detonatesAt) {
                triggerMegaExplosion(bomb.x, bomb.y, now);
                addPopup(bomb.x, bomb.y - .07f, "PAW BOMB!", coral);
                it.remove();
            }
        }
    }

    private void updateLightningStrikes(long now) {
        Iterator<LightningStrike> it = lightningStrikes.iterator();
        while (it.hasNext()) {
            LightningStrike strike = it.next();
            if (!strike.resolved && now >= strike.impactAt) {
                strike.resolved = true;
                lightningFlashUntil = Math.max(lightningFlashUntil, now + 110L);
                triggerShake(now, 0.42f);
                Enemy target = strike.target;
                if (strike.bonusType == 1) {
                    hitBonusBoneAt(boneX, boneY, .001f, .001f, now);
                } else if (strike.bonusType == 2) {
                    hitBonusMouseAt(mouseX, mouseY, .001f, .001f, now);
                } else if (target != null && !isSpecialEnemyAnimating(target)
                        && enemies.contains(target) && target.specialType == SPECIAL_GRAVITY) {
                    beginGravityFall(target, now);
                } else if (target != null && !isSpecialEnemyAnimating(target)
                        && enemies.contains(target) && target.specialType == SPECIAL_PHANTOM) {
                    if (isPhantomVulnerable(target, now)) beginPhantomDeath(target, now);
                } else if (target != null && enemies.remove(target)) {
                    if (target.isBoss) spawnBossDeathSparks(target, now);
                    int points = (4 - target.row) * 15;
                    awardEnemyPoints(points, now);
                    addBlast(target.x, target.y, Color.rgb(120, 220, 255), false, now);
                    addPopup(target.x, target.y - .025f, "+" + points, Color.rgb(120, 220, 255));
                }
            }
            if (strike.resolved && now - strike.impactAt > 360L) it.remove();
        }
    }

    private void triggerMegaExplosion(float cx, float cy, long now) {
        blasts.add(new Blast(cx, cy, gold, false, now, random.nextFloat() * 6.2832f, true));
        blasts.add(new Blast(cx, cy, white, false, now, random.nextFloat() * 6.2832f, false, true));
        triggerShake(now, 1.55f);
        hitStopUntil = now + HIT_STOP_MS;
        addPopup(cx, cy - 0.025f, "MEGA BLAST!", coral);
        playSound(PRIO_HIT, SND_MEGA_BOOM);

        float radiusX = 0.145f;
        float radiusY = 0.165f;
        hitBonusCollectablesInBlast(cx, cy, radiusX, Math.max(radiusY, .36f), now);
        Iterator<Shot> enemyBulletClear = dogShots.iterator();
        while (enemyBulletClear.hasNext()) {
            Shot bullet = enemyBulletClear.next();
            float bx = (bullet.x - cx) / radiusX, by = (bullet.y - cy) / radiusY;
            if (bx * bx + by * by <= 1.35f) enemyBulletClear.remove();
        }
        Iterator<Enemy> ei = enemies.iterator();
        while (ei.hasNext()) {
            Enemy e = ei.next();
            if (isSpecialEnemyAnimating(e)
                    || (e.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(e, now))) continue;
            float dx = (e.x - cx) / radiusX;
            float dy = (e.y - cy) / radiusY;
            if (dx * dx + dy * dy <= 1f) {
                if (e.isBoss) {
                    damageEnemy(e, 3, now);
                    if (e.hp > 0) {
                        e.flashUntil = now + 180L;
                        addBlast(e.x, e.y, gold, false, now);
                    } else {
                        ei.remove();
                        spawnBossDeathSparks(e, now);
                        int pts = 250 + wave * 40;
                        awardEnemyPoints(pts, now);
                        addBlast(e.x, e.y, gold, true, now);
                        addPopup(e.x, e.y - 0.015f, "+" + pts, gold);
                    }
                } else if (e.specialType == SPECIAL_GRAVITY) {
                    beginGravityFall(e, now);
                } else if (e.specialType == SPECIAL_PHANTOM) {
                    beginPhantomDeath(e, now);
                } else {
                    ei.remove();
                    int pts = e.isBoss ? (250 + wave * 40) : (4 - e.row) * 10 * e.maxHp;
                    awardEnemyPoints(pts, now);
                    int col = e.isBoss ? gold : rowColours[e.row];
                    addBlast(e.x, e.y, col, e.isBoss, now);
                    addPopup(e.x, e.y - 0.015f, "+" + pts, col);
                }
            }
        }
    }

    private void updateEnemyFormation(long now, float dt, boolean demoMode) {
        if (enemies.isEmpty() || (!demoMode && now < freezeUntil)) return;
        for (Enemy trailEnemy : enemies) {
            if (isSpecialEnemyAnimating(trailEnemy)) continue;
            trailEnemy.trailX += (trailEnemy.x - trailEnemy.trailX) * 0.45f;
            trailEnemy.trailY += (trailEnemy.y - trailEnemy.trailY) * 0.45f;
        }

        ArrayList<Enemy> bosses = new ArrayList<>();
        for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
            if (e.isBoss) {
                bosses.add(e);
                lastBossX = e.x; lastBossY = e.y; bossVictoryType = e.bossType;
                float bossHealth = e.hp / (float) Math.max(1, e.maxHp);
                float phaseSpeed = bossHealth < .30f ? 2.35f : bossHealth < .60f ? 1.85f : 1.45f;
                float typeSpeed = e.bossType == BOSS_BULLDOG ? 1.10f
                        : e.bossType == BOSS_DOBERMAN ? 1.15f : 1.0f;
                float attackSlow = (e.bossBeamCharging || now < e.bossBeamUntil) ? 0.24f : 1f;
                if (e.bossType == BOSS_DOBERMAN && bossEncounterActive) {
                    if (e.bossTeleportPhase == 0 && now >= e.nextBossTeleportAt
                            && !e.bossBeamCharging && now >= e.bossBeamUntil) {
                        e.bossTeleportFromX = e.x;
                        boolean longJump = random.nextBoolean();
                        float distance = longJump ? (.27f + random.nextFloat() * .11f)
                                : (.12f + random.nextFloat() * .08f);
                        float direction = random.nextBoolean() ? 1f : -1f;
                        float destination = e.x + distance * direction;
                        if (destination < .12f || destination > .88f) destination = e.x - distance * direction;
                        e.bossTeleportToX = Math.max(.12f, Math.min(.88f, destination));
                        e.bossTeleportPhase = 1;
                        e.bossTeleportPhaseAt = now;
                        e.flashUntil = now + 180L;
                        addBlast(e.x, e.y, Color.rgb(255, 45, 105), false, now);
                        playSound(PRIO_NOTE, SND_TELEPORT);
                    }
                    if (e.bossTeleportPhase == 1 && now - e.bossTeleportPhaseAt >= 150L) {
                        e.x = e.bossTeleportToX;
                        e.baseX += e.x - e.bossTeleportFromX;
                        e.homeX = e.baseX;
                        e.trailX = e.x; e.trailY = e.y;
                        e.bossTeleportPhase = 2;
                        e.bossTeleportPhaseAt = now;
                        e.flashUntil = now + 240L;
                        addBlast(e.x, e.y, Color.rgb(255, 65, 135), true, now);
                        triggerShake(now, .16f);
                    } else if (e.bossTeleportPhase == 2
                            && now - e.bossTeleportPhaseAt >= 220L) {
                        e.bossTeleportPhase = 0;
                        e.nextBossTeleportAt = now + 4600L + random.nextInt(2800);
                    }
                }
                if (e.bossTeleportPhase == 0)
                    e.x += enemySpeed * phaseSpeed * typeSpeed * attackSlow * dt * e.rowDir;
                if (e.x > 0.88f) {
                    e.x = 0.88f;
                    e.rowDir = -1f;
                } else if (e.x < 0.12f) {
                    e.x = 0.12f;
                    e.rowDir = 1f;
                }
                float bossSweepHealth = e.hp / (float) Math.max(1, e.maxHp);
                float sweep = bossSweepHealth < .34f ? .034f : bossSweepHealth < .67f ? .022f : .012f;
                float targetBossY = e.baseY + (float) Math.sin(now * (bossSweepHealth < .34f ? .009f : .004f) + e.bossType * 1.7f) * sweep;
                e.y += (targetBossY - e.y) * 0.25f;
                lastBossX = e.x; lastBossY = e.y;
            }
        }
        if (bosses.size() >= 2) {
            for (int i = 0; i < bosses.size(); i++) {
                for (int j = i + 1; j < bosses.size(); j++) {
                    Enemy b1 = bosses.get(i);
                    Enemy b2 = bosses.get(j);
                    float minDist = 0.125f;
                    float dxBoss = b2.x - b1.x;
                    if (Math.abs(dxBoss) < minDist) {
                        float overlap = (minDist - Math.abs(dxBoss)) * 0.5f;
                        if (dxBoss >= 0f) {
                            b1.x = Math.max(0.10f, b1.x - overlap);
                            b2.x = Math.min(0.90f, b2.x + overlap);
                            b1.rowDir = -1f;
                            b2.rowDir = 1f;
                        } else {
                            b1.x = Math.min(0.90f, b1.x + overlap);
                            b2.x = Math.max(0.10f, b2.x - overlap);
                            b1.rowDir = 1f;
                            b2.rowDir = -1f;
                        }
                    }
                }
            }
        }

        if (waveMoveMode == MOVE_ALTERNATING_ROWS) {
            float[] rowMin = {1f, 1f, 1f, 1f};
            float[] rowMax = {0f, 0f, 0f, 0f};
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (e.diving || e.isBoss) continue;
                int r = Math.max(0, Math.min(3, e.row));
                rowMin[r] = Math.min(rowMin[r], e.x);
                rowMax[r] = Math.max(rowMax[r], e.x);
            }
            boolean[] flipRow = new boolean[4];
            for (int r = 0; r < 4; r++) {
                float rDir = (r % 2 == 0) ? formationDir : -formationDir;
                float rDx = enemySpeed * 1.15f * dt * rDir;
                if (rowMax[r] > 0f && (rowMax[r] + rDx > 0.93f || rowMin[r] + rDx < 0.07f)) {
                    flipRow[r] = true;
                }
            }
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (e.diving || e.isBoss) continue;
                int r = Math.max(0, Math.min(3, e.row));
                float rDir = (r % 2 == 0) ? formationDir : -formationDir;
                e.rowDir = rDir;
                if (flipRow[r]) {
                    e.y += stepDown * (demoMode ? 0.55f : 0.72f);
                    e.x -= rDir * enemySpeed * 2.2f * dt;
                } else {
                    e.x += enemySpeed * 1.15f * dt * rDir;
                }
            }
            if (flipRow[0] || flipRow[1] || flipRow[2] || flipRow[3]) {
                formationDir *= -1f;
            }
            return;
        }

        if (waveMoveMode == MOVE_SPIRAL || waveMoveMode == MOVE_ACCORDION) {
            updateBoundedFormation(now, dt);
            return;
        }
        float min = 1f, max = 0f;
        int formationMembers = 0;
        for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
            // Teleporters can jump independently within their assigned side of the
            // screen. They must not make the main formation think it has reached
            // both edges at once, otherwise the formation can repeatedly step down.
            if (e.diving || e.isBoss || e.canTeleport) continue;
            float edgeX = (waveMoveMode == MOVE_ZIGZAG || waveMoveMode == MOVE_SINE_WEAVE)
                    ? e.baseX : e.x;
            min = Math.min(min, edgeX);
            max = Math.max(max, edgeX);
            formationMembers++;
        }
        // The last surviving enemies can all be in a dive at the same time.
        // In that case there is no ordinary formation to move, but the dive
        // animation below must still run. Do not return from this method here.
        if (formationMembers > 0) {
            float dx = enemySpeed * dt * formationDir;
            boolean hitEdge = formationDir > 0f
                    ? (max >= 0.925f || max + dx > 0.93f)
                    : (min <= 0.075f || min + dx < 0.07f);
            if (hitEdge) {
                formationDir *= -1f;
                for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                    if (!e.diving && !e.isBoss) {
                        float descentScale = 1f;
                        if (waveMoveMode == MOVE_ZIGZAG || waveMoveMode == MOVE_SINE_WEAVE) {
                            float levelScale = Math.min(0.70f, 0.52f + Math.max(0, wave - 1) * 0.012f);
                            float difficultyScale = difficulty == DIFF_EASY ? 0.92f
                                    : difficulty == DIFF_HARD ? 1.08f : 1.0f;
                            descentScale = levelScale * difficultyScale;
                        }
                        e.y += stepDown * (demoMode ? 0.65f : descentScale);
                        e.baseY = e.y;
                    }
                }
            } else {
                for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                    if (!e.diving && !e.isBoss) {
                        e.x += dx;
                        e.baseX += dx;
                        e.rowDir = formationDir;
                    }
                }
            }
        }

        if (waveMoveMode == MOVE_SINE_WEAVE) {
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (!e.diving && !e.isBoss) {
                    float phase = now * 0.0046f + e.col * 0.82f + e.row * 0.62f;
                    float wy = e.baseY + (float) Math.sin(phase) * 0.043f;
                    float wx = e.baseX + (float) Math.sin(phase * 0.72f + e.row * 0.70f) * 0.024f;
                    float previousX = e.x;
                    e.y += (wy - e.y) * 0.30f;
                    e.x += (wx - e.x) * 0.24f;
                    e.x = Math.max(.065f, Math.min(.935f, e.x));
                    if (Math.abs(e.x - previousX) > 0.00002f) {
                        e.rowDir = e.x >= previousX ? 1f : -1f;
                    }
                }
            }
        } else if (waveMoveMode == MOVE_SWARM) {
            // Four separate quadrants orbit their own centres, then regroup.
            float cycle = (float) ((now - lastSpecialEnemyMoveAt) % 7600L) / 7600f;
            float orbitAmount = cycle < .72f ? 1f : Math.max(0f, (1f - cycle) / .28f);
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (!e.diving && !e.isBoss) {
                    float qx = e.col < 4 ? .285f : .715f;
                    float qy = e.row < 2 ? .285f : .505f;
                    float localX = (e.col % 4 - 1.5f) * .025f;
                    float localY = (e.row % 2 == 0 ? -.022f : .022f);
                    float angle = now * .0032f + (e.row < 2 ? 0f : (float)Math.PI) + (e.col < 4 ? 0f : (float)Math.PI * .5f);
                    float radiusX = (.045f + Math.abs(localX)) * orbitAmount;
                    float radiusY = (.045f + Math.abs(localY)) * orbitAmount;
                    float targetX = qx + localX * (1f - orbitAmount) + (float)Math.cos(angle) * radiusX;
                    float targetY = qy + localY * (1f - orbitAmount) + (float)Math.sin(angle) * radiusY;
                    if (cycle >= .72f) {
                        targetX = e.baseX;
                        targetY = e.baseY;
                    }
                    float prevX = e.x;
                    e.x += (targetX - e.x) * .075f;
                    e.y += (targetY - e.y) * .075f;
                    if (Math.abs(e.x - prevX) > .00002f) e.rowDir = e.x >= prevX ? 1f : -1f;
                }
            }
        } else if (waveMoveMode == MOVE_PINCER) {
            // Pincer attack, regroup, then hold the original formation for five seconds.
            final long pincerAttackMs = 2600L;
            final long pincerReturnMs = 1500L;
            final long pincerRestMs = 5000L;
            long cycleLength = pincerAttackMs + pincerReturnMs + pincerRestMs;
            long elapsed = now - lastSpecialEnemyMoveAt;
            if (elapsed >= cycleLength) {
                lastSpecialEnemyMoveAt = now;
                elapsed = 0L;
            }
            boolean attacking = elapsed < pincerAttackMs;
            boolean returning = elapsed >= pincerAttackMs
                    && elapsed < pincerAttackMs + pincerReturnMs;
            float returnProgress = returning
                    ? (elapsed - pincerAttackMs) / (float) pincerReturnMs : 1f;
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (!e.diving && !e.isBoss) {
                    float previousX = e.x;
                    float side = e.col < 4 ? -1f : 1f;
                    float spread = .055f + e.row * .018f;
                    float attackPhase = (float) Math.sin(
                            (attacking ? elapsed : pincerAttackMs) * .00115f);
                    float pincerX = .5f + side * spread
                            + side * attackPhase * (.19f + e.row * .012f);
                    float pincerY = e.baseY + (float) Math.sin(
                            (attacking ? now : lastSpecialEnemyMoveAt + pincerAttackMs) * .0035f
                                    + e.col * .7f) * .018f;
                    float targetX = attacking ? pincerX
                            : returning ? pincerX + (e.baseX - pincerX) * returnProgress : e.baseX;
                    float targetY = attacking ? pincerY
                            : returning ? pincerY + (e.baseY - pincerY) * returnProgress : e.baseY;
                    e.x = Math.max(.065f, Math.min(.935f, targetX));
                    e.y = targetY;
                    if (Math.abs(e.x - previousX) > 0.00002f) {
                        e.rowDir = e.x >= previousX ? 1f : -1f;
                    }
                }
            }
        } else if (waveMoveMode == MOVE_ZIGZAG) {
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (!e.diving && !e.isBoss) {
                    float prevX = e.x;
                    float phase = (now * .0028f + e.col * .75f + e.row * .35f) % (float) (Math.PI * 2);
                    float triangle = (float) (2.0 / Math.PI) * (float) Math.asin(Math.sin(phase));
                    float zx = e.baseX + triangle * .045f;
                    float zy = e.baseY + (float) Math.sin(phase * .5f) * .012f;
                    e.x += (zx - e.x) * 0.35f;
                    e.y += (zy - e.y) * 0.35f;
                    if (Math.abs(e.x - prevX) > 0.00002f) e.rowDir = e.x >= prevX ? 1f : -1f;
                }
            }
        } else if (waveMoveMode == MOVE_FORMATION_BREAK) {
            if (now > lastSpecialEnemyMoveAt + 6200L) {
                lastSpecialEnemyMoveAt = now;
                formationBreakUntil = now + 2100L;
            }
            if (now < formationBreakUntil) {
                for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                    if (!e.diving && !e.isBoss) {
                        float prevX = e.x;
                        float a = now * .003f + e.col * .9f + e.row * .55f;
                        float orbit = .10f + e.row * .025f;
                        float tx = .5f + (float) Math.cos(a) * orbit;
                        float ty = .35f + (float) Math.sin(a) * .11f;
                        e.x = Math.max(.12f, Math.min(.88f, e.x + (tx - e.x) * .045f));
                        e.y = Math.max(.25f, Math.min(.58f, e.y + (ty - e.y) * .045f));
                        if (Math.abs(e.x - prevX) > 0.00002f) e.rowDir = e.x >= prevX ? 1f : -1f;
                    }
                }
            } else {
                for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                    if (!e.diving && !e.isBoss) {
                        float prevX = e.x;
                        e.x += (e.baseX - e.x) * .045f;
                        e.y += (e.baseY - e.y) * .045f;
                        if (Math.abs(e.x - prevX) > 0.00002f) e.rowDir = e.x >= prevX ? 1f : -1f;
                    }
                }
            }
        } else if ((waveMoveMode == MOVE_DIVE_BOMBERS || waveMoveMode == MOVE_SPIRAL_DIVERS) && !demoMode) {
            long diveInterval = waveMoveMode == MOVE_SPIRAL_DIVERS ? 5600L
                    : (wave == 20 && !testRun ? 3900L : 4600L);
            if (now - lastDiveAt > diveInterval) {
                lastDiveAt = now;
                ArrayList<Enemy> candidates = new ArrayList<>();
                for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                    if (!e.diving && !e.isBoss) candidates.add(e);
                }
                int launchCount = Math.min(waveMoveMode == MOVE_SPIRAL_DIVERS ? 6 : 7,
                        candidates.size());
                for (int i = 0; i < launchCount; i++) {
                    int chosenIndex = random.nextInt(candidates.size());
                    if ((waveMoveMode == MOVE_SPIRAL_DIVERS || (wave == 20 && !testRun))
                            && candidates.size() > 1
                            && candidates.get(chosenIndex) == lastSpiralDiver) {
                        chosenIndex = (chosenIndex + 1 + random.nextInt(candidates.size() - 1))
                                % candidates.size();
                    }
                    Enemy e = candidates.remove(chosenIndex);
                    e.diving = true;
                    e.diveOriginX = e.x;
                    e.diveOriginY = e.y;
                    boolean spiralBomber = waveMoveMode == MOVE_SPIRAL_DIVERS
                            || (wave == 20 && !testRun && (i % 2 == 1));
                    e.diveStyle = spiralBomber ? 3 : random.nextInt(2);
                    e.diveDirection = random.nextBoolean() ? 1f : -1f;
                    e.divePhase = 0f;
                    e.diveBounced = false;
                    if (spiralBomber) lastSpiralDiver = e;
                }
            }
            for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
                if (e.diving) {
                    float prevX = e.x;
                    e.divePhase += dt * (e.diveStyle >= 3 ? 0.00016f : 0.00058f);
                    if (e.divePhase < 0.55f) {
                        float u = e.divePhase / 0.55f;
                        float easedU = u * u * (3f - 2f * u);
                        if (e.diveStyle >= 3) {
                            // Spiral divers make a slower, compact orbit entirely in the enemy zone.
                            float enemyBottom = Math.min(.70f, e.diveOriginY + .12f);
                            float diveDepth = Math.max(.035f, enemyBottom - e.diveOriginY);
                            float angle = u * (float) Math.PI * 9f * e.diveDirection + e.col * .7f;
                            float radius = .125f * u;
                            e.x = Math.max(.07f, Math.min(.93f,
                                    e.diveOriginX + (float) Math.cos(angle) * radius));
                            e.y = Math.max(.10f, Math.min(enemyBottom,
                                    e.diveOriginY + easedU * diveDepth
                                            + (float) Math.sin(angle) * radius * .38f));
                        } else {
                            // Dive bombers retain their approved diagonal attack unchanged.
                            e.y = e.diveOriginY + easedU * 0.56f;
                            e.x = e.diveOriginX + e.diveDirection * .19f * easedU;
                        }
                        if (e.y >= DIVE_FLOOR_Y) diverBounce(e);
                    } else if (e.divePhase < 1.0f) {
                        float u = (e.divePhase - 0.55f) / 0.45f;
                        float easedReturn = u * u * (3f - 2f * u);
                        float divePeakY = e.diveStyle >= 3
                                ? Math.min(.70f, e.diveOriginY + .12f)
                                : e.diveOriginY + 0.56f;
                        if (e.diveBounced) divePeakY = e.diveBounceY;
                        e.y = divePeakY + (e.baseY - divePeakY) * easedReturn;
                        e.x = e.x + (e.baseX - e.x) * (0.14f + 0.12f * easedReturn);
                        if (e.diveStyle >= 3) {
                            e.y = Math.max(.10f, Math.min(.70f, e.y));
                            e.x = Math.max(.07f, Math.min(.93f, e.x));
                        }
                    } else {
                        e.diving = false;
                        e.x = e.baseX;
                        e.y = e.baseY;
                        e.rowDir = formationDir;
                    }
                    if (e.diving && Math.abs(e.x - prevX) > 0.00001f) {
                        e.rowDir = (e.x >= prevX) ? 1f : -1f;
                    }
                }
            }
        }
        Iterator<Enemy> barrierDestroyed = enemies.iterator();
        while (barrierDestroyed.hasNext()) {
            if (barrierDestroyed.next().destroyAfterBarrierHit) barrierDestroyed.remove();
        }
    }

    /**
     * Spiral and accordion formations are placed from each dog's fixed home
     * position, so the side-to-side sweep and edge drop cannot distort them.
     * They never pause: the formation keeps moving, and it steps down slowly
     * over time, capped so the bottom row never reaches the shields.
     */
    private void updateBoundedFormation(long now, float dt) {
        specialDropY = Math.min(BOUNDED_MAX_DROP, specialDropY + dt * BOUNDED_DROP_PER_MS);
        specialDropShown += (specialDropY - specialDropShown) * Math.min(1f, dt * 0.004f);
        long since = Math.max(0L, now - lastSpecialEnemyMoveAt);
        if (waveMoveMode == MOVE_SPIRAL) placeSpiral(since);
        else placeAccordion(since);
    }

    /** Sunflower (Vogel) spiral. The shape forms, holds, unforms and repeats while the spin never stops. */
    private void placeSpiral(long since) {
        final long formMs = 2500L, holdMs = 15000L, unformMs = 2500L;
        final long cycleMs = formMs + holdMs + unformMs;
        long elapsed = since % cycleMs;
        float shape;
        if (elapsed < formMs) {
            shape = elapsed / (float) formMs;
        } else if (elapsed < formMs + holdMs) {
            shape = 1f;
        } else {
            shape = 1f - (elapsed - formMs - holdMs) / (float) unformMs;
        }
        float spin = (since / 1000f) * SPIRAL_SPIN_RATE;
        float drop = specialDropShown;
        for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
            if (e.isBoss || e.diving) continue;
            int slot = Math.min(3, e.row) * 8 + Math.min(7, e.col);
            double angle = slot * SPIRAL_GOLDEN_ANGLE + spin;
            float radius = (float) Math.sqrt((slot + 0.5f) / GRID_SLOTS);
            float tx = 0.5f + (float) Math.cos(angle) * SPIRAL_RX * radius;
            float ty = SPIRAL_CY + drop + (float) Math.sin(angle) * SPIRAL_RY * radius;
            float hx = e.homeX, hy = e.homeY + drop;
            moveBoundedEnemy(e, hx + (tx - hx) * shape, hy + (ty - hy) * shape);
        }
    }

    /** Bellows accordion, 15% faster, looping with no rest between squeezes. */
    private void placeAccordion(long since) {
        final long splitMs = 2000L, bellowsMs = 6000L, returnMs = 2000L;
        final long cycleMs = splitMs + bellowsMs + returnMs;
        long elapsed = (long) (since * ACCORDION_SPEED) % cycleMs;
        float envelope;
        float bellowsTime;
        if (elapsed < splitMs) {
            envelope = elapsed / (float) splitMs;
            bellowsTime = 0f;
        } else if (elapsed < splitMs + bellowsMs) {
            envelope = 1f;
            bellowsTime = (elapsed - splitMs) / 1000f;
        } else {
            envelope = 1f - (elapsed - splitMs - bellowsMs) / (float) returnMs;
            bellowsTime = bellowsMs / 1000f;
        }
        // open runs 0..1 with two full squeeze-and-stretch cycles over the bellows phase
        float bellowsPhase = bellowsTime * (float) (Math.PI * 2.0) * (2f / 6f);
        float open = envelope * (0.5f + 0.5f * (float) Math.sin(bellowsPhase));
        float scale = 1f - 0.52f * open;
        float gap = 0.095f * open;
        float drop = specialDropShown;
        for (Enemy e : enemies) {
                if (isSpecialEnemyAnimating(e)) continue;
            if (e.isBoss || e.diving) continue;
            float side = e.col < 4 ? -1f : 1f;
            float tx = 0.5f + (e.homeX - 0.5f) * scale + side * gap;
            moveBoundedEnemy(e, tx, e.homeY + drop);
        }
    }

    private void moveBoundedEnemy(Enemy e, float tx, float ty) {
        float prevX = e.x;
        e.x = Math.max(0.07f, Math.min(0.93f, tx));
        e.y = ty;
        if (Math.abs(e.x - prevX) > 0.00002f) e.rowDir = e.x >= prevX ? 1f : -1f;
    }

    private static final float DIVE_FLOOR_Y = 0.76f; // dives turn back above the shields

    /** A diver that reaches the shield line turns back. A shield in its column loses one hit. */
    private void diverBounce(Enemy e) {
        e.diveBounced = true;
        e.diveBounceX = e.x;
        e.diveBounceY = Math.min(e.y, DIVE_FLOOR_Y);
        e.y = e.diveBounceY;
        e.divePhase = 0.55f;
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < shields.size(); i++) {
            Shield s = shields.get(i);
            if (s.hp > 0 && Math.abs(e.x - s.x) < s.width * 0.52f) {
                s.hp--;
                if (s.hp <= 0) shields.remove(i);
                addBlast(e.x, e.diveBounceY, coral, false, now);
                playSound(PRIO_NOTE, SND_ARMOR);
                // The barrier and bomber each take one hit independently.
                if (e.hp > 1) {
                    e.hp--;
                } else {
                    e.destroyAfterBarrierHit = true;
                    e.diving = false;
                    addBlast(e.x, e.diveBounceY, gold, true, now);
                    awardEnemyPoints((4 - e.row) * 10 * e.maxHp, now);
                }
                break;
            }
        }
    }

    private void updateSpecialEnemyActions(long now, float dt) {
        if (wave < 4 || now < freezeUntil) return;
        ArrayList<Enemy> reinforcements = new ArrayList<>();
        for (Enemy e : enemies) {
            if (e.isBoss) {
                if (e.bossType == BOSS_DOBERMAN) {
                    if (e.bossAttackShotsLeft > 0 && now >= e.bossAttackNextAt) {
                        fireDobermanAttackShot(e, now);
                        e.bossAttackShotsLeft--;
                        e.bossAttackIndex++;
                        e.bossAttackNextAt = now + (e.bossAttackMode == 1 ? 260L : 520L);
                    }
                    if (e.bossBeamCharging && now - e.bossBeamChargeAt >= BOSS_BEAM_CHARGE_MS) {
                        e.bossBeamCharging = false;
                        e.bossBeamUntil = now + BOSS_BEAM_DURATION_MS;
                        e.bossBeamX = e.x;
                        e.nextBossBeamAt = now + 7600L + random.nextInt(1800);
                        playSound(PRIO_OVER, SND_BOSS_BEAM);
                        triggerShake(now, .24f);
                    } else if (e.bossBeamCharging) {
                        e.bossBeamX = e.x;
                    } else if (!e.bossBeamCharging && now >= e.nextBossBeamAt) {
                        e.bossBeamCharging = true;
                        e.bossBeamChargeAt = now;
                        e.bossBeamX = e.x;
                        addPopup(e.x, e.y - .075f, "RED BEAM CHARGING!", coral);
                        playSound(PRIO_HIT, SND_BOSS_BEAM);
                    }
                    float beamHalfWidth = (Math.max(25f, getHeight() * .052f) * .5f
                            + Math.min(getWidth(), getHeight()) * .020f)
                            / Math.max(1f, getWidth());
                    float visorBeamStartY = e.y - Math.min(getWidth(), getHeight()) * .132f
                            / Math.max(1f, getHeight()) * .15f;
                    if (now < e.bossBeamUntil && !charlieDown(now)
                            && Math.abs(playerX - e.bossBeamX) < beamHalfWidth
                            && playerY > visorBeamStartY) {
                        if (isPlayerInvincible(now)) {
                            e.bossBeamUntil = now;
                            addBlast(playerX, playerY, touchInvincible ? mint : blue, true, now);
                            spawnBossSparks(playerX, playerY, 22, now, touchInvincible ? mint : blue);
                            addPopup(playerX, playerY - .05f, touchInvincible ? "INVINCIBLE!" : "SHIELD BLOCKED!", mint);
                            playSound(PRIO_HIT, SND_SHIELD);
                        } else if (now - hitAt >= CHARLIE_HIT_MS) {
                            e.bossBeamUntil = now;
                            onBossBeamImpact(now);
                            loseLife(now);
                        }
                    }
                }
                float health = e.hp / (float) Math.max(1, e.maxHp);
                if (health < .42f) {
                    if (e.nextReinforceAt == 0L) e.nextReinforceAt = now + 4200L;
                    if (now >= e.nextReinforceAt && enemies.size() < 42) {
                        for (int side = -1; side <= 1; side += 2) {
                            Enemy minion = new Enemy(Math.max(.08f, Math.min(.92f, e.x + side * .055f)), e.y + .10f, 2, side < 0 ? 2 : 5, 1, false);
                            minion.baseX = minion.x;
                            minion.baseY = minion.y;
                            minion.rowDir = side;
                            reinforcements.add(minion);
                        }
                        e.nextReinforceAt = now + 8500L;
                        addPopup(e.x, e.y - .07f, "REINFORCEMENTS!", coral);
                        triggerShake(now, .25f);
                    }
                }
                continue;
            }
            if (e.diving || isSpecialEnemyAnimating(e)) continue;
            if (e.canTeleport && e.y <= .53f) {
                if (e.nextTeleportAt == 0L) e.nextTeleportAt = now + 3500L + random.nextInt(2000);
                if (now >= e.nextTeleportAt) {
                    float span = Math.max(.04f, e.teleportMaxX - e.teleportMinX);
                    float offset = span * (.22f + random.nextFloat() * .12f);
                    float direction = random.nextBoolean() ? 1f : -1f;
                    float oldX = e.x;
                    float destination = e.x + offset * direction;
                    if (destination < e.teleportMinX || destination > e.teleportMaxX) destination = e.x - offset * direction;
                    e.x = Math.max(e.teleportMinX, Math.min(e.teleportMaxX, destination));
                    e.baseX = Math.max(e.teleportMinX, Math.min(e.teleportMaxX, e.baseX + (e.x - oldX)));
                    e.homeX = e.baseX;
                    e.trailX = e.x;
                    e.trailY = e.y;
                    e.flashUntil = now + 260L;
                    e.nextTeleportAt = now + 4800L + random.nextInt(2400);
                    addBlast(oldX, e.y, Color.rgb(175, 90, 255), false, now);
                    addBlast(e.x, e.y, Color.rgb(190, 105, 255), true, now);
                    playSound(PRIO_NOTE, SND_TELEPORT);
                }
            }
        }
        enemies.addAll(reinforcements);
    }

    /** Fires one of the Bulldog's four shoulder-cannon barrels. */
    private void fireBulldogMissile(Enemy boss, long now) {
        float unit = Math.min(getWidth(), getHeight()) * .132f;
        int turret = boss.bulldogTurretIndex & 3;
        int side = (turret % 2 == 0) ? -1 : 1;
        float barrelOffset = (turret < 2) ? -.095f : .095f;
        float sx = Math.max(.035f, Math.min(.965f,
                boss.x + side * 1.64f * unit / Math.max(1f, getWidth())));
        float sy = boss.y - .16f * unit / Math.max(1f, getHeight())
                + barrelOffset * unit / Math.max(1f, getHeight());
        float vx = Math.max(-.00016f, Math.min(.00016f, (playerX - sx) * .00022f));
        float vy = enemyShotSpeed * 1.08f;
        dogShots.add(Shot.bossMissile(sx, sy, vx, vy, 1));

        int flame = Color.rgb(255, 132, 38);
        addEnemyParticle(sx, sy, (random.nextFloat() - .5f) * .00016f,
                -.00018f, 300f, .0052f, gold);
        addEnemyParticle(sx, sy, (random.nextFloat() - .5f) * .00020f,
                -.00012f, 240f, .0042f, flame);
        spawnBossSparks(sx, sy, 7, now, turret % 2 == 0 ? gold : Color.rgb(80, 225, 255));
    }

    /** Fires one of the Doberman's six wing/fin cannons. Missile aim is fixed at launch. */
    private void fireDobermanAttackShot(Enemy boss, long now) {
        int index = boss.bossAttackIndex % 6;
        float[] muzzleX = {-.090f, -.090f, -.115f, .090f, .090f, .115f};
        float[] muzzleY = {-.024f, .018f, .050f, -.024f, .018f, .050f};
        float sx = Math.max(.035f, Math.min(.965f, boss.x + muzzleX[index]));
        float sy = boss.y + muzzleY[index];
        float tx = playerX;
        float ty = playerY;
        float dx = tx - sx;
        float dy = ty - sy;
        float length = Math.max(.0001f, (float) Math.hypot(dx, dy));
        if (boss.bossAttackMode == 1) {
            float speed = .00072f;
            float spread = ((boss.bossAttackIndex % 5) - 2) * .000045f;
            float vx = dx / length * speed + spread;
            float vy = dy / length * speed;
            dogShots.add(Shot.bossAttackShot(sx, sy, vx, vy, false, tx, ty));
        } else {
            float speed = .00048f;
            dogShots.add(Shot.bossAttackShot(sx, sy, dx / length * speed,
                    dy / length * speed, true, tx, ty));
        }
        // Short-lived gold/orange muzzle flash and sparks at the firing port.
        addEnemyParticle(sx, sy, (random.nextFloat() - .5f) * .00010f,
                -.00012f, 190f, .010f,
                boss.bossAttackMode == 1 ? gold : Color.rgb(255, 115, 35));
        boss.lastBossFireAt = now;
    }

    private boolean isSpecialEnemyAnimating(Enemy e) {
        return e.gravityFalling || e.phantomDying;
    }

    private boolean isPhantomVulnerable(Enemy e, long now) {
        if (e.specialType != SPECIAL_PHANTOM || e.phantomDying) return true;
        long elapsed = Math.floorMod(now - e.phantomCycleAt, PHANTOM_CYCLE_MS);
        // Phantoms are vulnerable only while fully visible, never during either fade.
        return elapsed < 2000L;
    }

    private int phantomVisibilityAlpha(Enemy e, long now) {
        long elapsed = Math.floorMod(now - e.phantomCycleAt, PHANTOM_CYCLE_MS);
        if (elapsed < 2000L) return 255;
        if (elapsed < 2500L) return 255 - (int) (178f * (elapsed - 2000L) / 500f);
        if (elapsed < 3500L) return 77;
        return 77 + (int) (178f * (elapsed - 3500L) / 500f);
    }

    private void beginGravityFall(Enemy e, long now) {
        if (e.gravityFalling) return;
        e.gravityFalling = true;
        e.hp = 0;
        e.gravityHitAt = now;
        e.gravityLastSparkAt = now;
        e.gravitySpeed = 0f;
        e.gravityStartX = e.x;
        e.gravityStartY = e.y;
        e.gravityWobblePhase = random.nextFloat() * 6.2832f;
        int points = (4 - e.row) * 10 * e.maxHp;
        if (mode == MODE_PLAYING) {
            awardEnemyPoints(points, now);
            addPopup(e.x, e.y - .02f, "+" + points, Color.rgb(115, 225, 255));
            playSound(PRIO_HIT, SND_ARMOR);
        }
        e.flashUntil = now + 180L;
    }

    private void beginPhantomDeath(Enemy e, long now) {
        if (e.phantomDying) return;
        e.phantomDying = true;
        e.hp = 0;
        e.phantomDeathAt = now;
        e.phantomDissolveSpawned = false;
        e.flashUntil = now + 180L;
        int points = (4 - e.row) * 10 * e.maxHp;
        if (mode == MODE_PLAYING) {
            awardEnemyPoints(points, now);
            addPopup(e.x, e.y - .02f, "PHANTOM BANISHED! +" + points, Color.rgb(190, 115, 255));
            playSound(PRIO_NOTE, SND_TELEPORT);
        }
    }

    private void addEnemyParticle(float x, float y, float vx, float vy, float life,
                                  float size, int colour) {
        enemyParticles.add(new EnemyParticle(x, y, vx, vy, life, size, colour));
    }

    private void updateSpecialEnemyStates(long now, float dt) {
        Iterator<Enemy> it = enemies.iterator();
        while (it.hasNext()) {
            Enemy e = it.next();
            if (e.specialType == SPECIAL_PHANTOM && !e.phantomDying
                    && now - e.phantomLastSmokeAt >= 105L) {
                e.phantomLastSmokeAt = now;
                addEnemyParticle(e.x + (random.nextFloat() - .5f) * .020f,
                        e.y + .018f, (random.nextFloat() - .5f) * .000045f,
                        .000035f + random.nextFloat() * .000045f, 480f,
                        .0018f + random.nextFloat() * .0013f,
                        random.nextBoolean() ? Color.rgb(165, 90, 245) : Color.rgb(105, 65, 185));
            }
            if (e.gravityFalling) {
                long age = Math.max(0L, now - e.gravityHitAt);
                if (age < GRAVITY_STUN_MS) {
                    e.x = e.gravityStartX + (float) Math.sin(age * .020f + e.gravityWobblePhase) * .0045f;
                    e.y = e.gravityStartY + (float) Math.sin(age * .045f) * .0016f;
                    continue;
                }
                // Time-based acceleration and a firm speed cap keep the fall fair at every frame rate.
                e.gravitySpeed = Math.min(.00058f, e.gravitySpeed + .00000018f * dt);
                e.x = Math.max(.045f, Math.min(.955f,
                        e.gravityStartX + (float) Math.sin(age * .006f + e.gravityWobblePhase) * .012f));
                e.y += e.gravitySpeed * dt;
                if (now - e.gravityLastSparkAt >= 78L) {
                    e.gravityLastSparkAt = now;
                    addEnemyParticle(e.x + (random.nextFloat() - .5f) * .012f,
                            e.y - .018f, (random.nextFloat() - .5f) * .00012f,
                            -.00018f - random.nextFloat() * .00012f, 360f,
                            .0022f + random.nextFloat() * .0014f,
                            random.nextBoolean() ? Color.rgb(105, 225, 255) : white);
                }
                boolean hitBarrier = false;
                for (int i = 0; i < shields.size(); i++) {
                    Shield shield = shields.get(i);
                    if (shield.hp > 0 && e.y >= shield.y - .018f
                            && e.y <= shield.y + shield.height
                            && Math.abs(e.x - shield.x) < shield.width * .52f + .018f) {
                        shield.hp--;
                        if (shield.hp <= 0) shields.remove(i);
                        addBlast(e.x, shield.y, Color.rgb(105, 225, 255), false, now);
                        if (mode == MODE_PLAYING) playSound(PRIO_NOTE, SND_ARMOR);
                        hitBarrier = true;
                        break;
                    }
                }
                if (hitBarrier) {
                    it.remove();
                    continue;
                }
                if (Math.abs(e.x - playerX) < .050f && Math.abs(e.y - playerY) < .050f) {
                    if (mode == MODE_PLAYING && !isPlayerInvincible(now)
                            && !charlieDown(now) && now - hitAt >= CHARLIE_HIT_MS) {
                        loseLife(now);
                    } else {
                        addBlast(e.x, e.y, touchInvincible ? mint : blue, false, now);
                    }
                    it.remove();
                    continue;
                }
                if (e.y > .98f) it.remove();
            } else if (e.phantomDying) {
                long age = Math.max(0L, now - e.phantomDeathAt);
                if (age >= PHANTOM_RISE_MS && !e.phantomDissolveSpawned) {
                    e.phantomDissolveSpawned = true;
                    float rise = .19f;
                    float cx = e.x;
                    float cy = e.y - rise;
                    for (int i = 0; i < 30; i++) {
                        float angle = random.nextFloat() * 6.2832f;
                        float speed = .00010f + random.nextFloat() * .00030f;
                        int colour = i % 3 == 0 ? Color.rgb(230, 180, 255)
                                : i % 3 == 1 ? Color.rgb(170, 75, 255) : Color.rgb(110, 45, 205);
                        addEnemyParticle(cx + (random.nextFloat() - .5f) * .035f,
                                cy + (random.nextFloat() - .5f) * .045f,
                                (float) Math.cos(angle) * speed,
                                (float) Math.sin(angle) * speed - .00010f,
                                520f + random.nextInt(220), .0025f + random.nextFloat() * .0024f, colour);
                    }
                    // Extra fragments originate from the floating R.I.P. lettering itself.
                    for (int i = 0; i < 10; i++) {
                        float angle = random.nextFloat() * 6.2832f;
                        float speed = .00012f + random.nextFloat() * .00022f;
                        addEnemyParticle(cx + (random.nextFloat() - .5f) * .040f,
                                cy - .025f + (random.nextFloat() - .5f) * .008f,
                                (float) Math.cos(angle) * speed,
                                (float) Math.sin(angle) * speed - .00008f,
                                480f + random.nextInt(180), .0018f + random.nextFloat() * .0018f,
                                i % 2 == 0 ? Color.rgb(235, 195, 255) : Color.rgb(175, 90, 255));
                    }
                    addBlast(cx, cy, Color.rgb(175, 85, 255), true, now);
                }
                if (age >= PHANTOM_RISE_MS + PHANTOM_DISSOLVE_MS) it.remove();
            }
        }

        Iterator<EnemyParticle> particles = enemyParticles.iterator();
        while (particles.hasNext()) {
            EnemyParticle particle = particles.next();
            particle.x += particle.vx * dt;
            particle.y += particle.vy * dt;
            particle.vy -= .000000035f * dt;
            particle.life -= dt;
            if (particle.life <= 0f) particles.remove();
        }
    }

    private void drawEnemyParticles(Canvas c, int w, int h) {
        p.setStyle(Paint.Style.FILL);
        for (EnemyParticle particle : enemyParticles) {
            int alpha = (int) (255f * Math.max(0f, Math.min(1f, particle.life / particle.maxLife)));
            p.setColor(withAlpha(particle.colour, alpha));
            float radius = Math.max(1.2f, particle.size * Math.min(w, h));
            c.drawCircle(particle.x * w, particle.y * h, radius, p);
        }
    }

    private void updateLeaderboardZoom(long now) {
        if (!lbZoomActive) return;
        if (lbZoomClosing) {
            if (now - lbZoomClosingAt >= LB_ZOOM_TRANS_MS) {
                lbZoomActive = false;
                lbZoomClosing = false;
            }
        } else {
            if (now - lbZoomStartedAt >= LB_ZOOM_HOLD_MS + LB_ZOOM_TRANS_MS * 2L) {
                lbZoomClosing = true;
                lbZoomClosingAt = now;
            }
        }
    }

    private float getLeaderboardZoomProgress(long now) {
        if (!lbZoomActive) return 0f;
        if (lbZoomClosing) {
            float t = Math.min(1f, Math.max(0f, (now - lbZoomClosingAt) / (float) LB_ZOOM_TRANS_MS));
            return 1f - smoothStep(t);
        }
        long elapsed = Math.max(0L, now - lbZoomStartedAt);
        if (elapsed < LB_ZOOM_TRANS_MS) {
            return smoothStep(elapsed / (float) LB_ZOOM_TRANS_MS);
        }
        if (elapsed < LB_ZOOM_TRANS_MS + LB_ZOOM_HOLD_MS) {
            return 1f;
        }
        long outElapsed = elapsed - (LB_ZOOM_TRANS_MS + LB_ZOOM_HOLD_MS);
        if (outElapsed < LB_ZOOM_TRANS_MS) {
            return 1f - smoothStep(outElapsed / (float) LB_ZOOM_TRANS_MS);
        }
        return 0f;
    }

    private static float smoothStep(float t) {
        float c = Math.max(0f, Math.min(1f, t));
        return c * c * (3f - 2f * c);
    }

    private void updatePopups(float dt) {
        Iterator<Popup> pi = popups.iterator();
        while (pi.hasNext()) {
            Popup pop = pi.next();
            pop.y -= 0.00009f * dt;
            pop.life -= dt;
            if (pop.life <= 0f) pi.remove();
        }
    }

    /** Autonomous attract-mode demo battle running silently behind the start/difficulty screens. */
    private void updateDemo(long now, float dt, int w, int h) {
        if (now >= demoNextDecision) {
            demoNextDecision = now + 180L;
            float desired = playerX;

            if (!parachuteCats.isEmpty()) {
                desired = parachuteCats.get(0).x;
            } else if (!shieldDrops.isEmpty()) {
                desired = shieldDrops.get(0).x;
            } else if (!boneDrops.isEmpty()) {
                desired = boneDrops.get(0).x;
            } else if (boneX > 0.12f && boneX < 0.88f) {
                desired = boneX + boneDir * 0.04f;
            } else if (!enemies.isEmpty()) {
                Enemy targetDog = enemies.get((int) ((now / 900L) % enemies.size()));
                desired = targetDog.x;
            }

            for (Shot ds : dogShots) {
                if (ds.y > 0.56f && ds.y < 0.91f && Math.abs(ds.x - desired) < 0.075f) {
                    desired = (ds.x < 0.5f) ? ds.x + 0.13f : ds.x - 0.13f;
                    break;
                }
            }
            demoTargetX = Math.max(0.06f, Math.min(0.94f, desired));
        }

        float diff = demoTargetX - playerX;
        float maxStep = dt * 0.00040f;
        if (Math.abs(diff) <= maxStep) {
            playerX = demoTargetX;
        } else {
            playerX += Math.signum(diff) * maxStep;
        }

        if (now - lastShot >= 320L && !charlieDown(now)) {
            lastShot = now;
            muzzleFlashUntil = now + 70L;
            shots.add(new Shot(playerX, playerY - 0.038f, -0.00080f));
        }

        updateEnemyFormation(now, dt, true);
        updateSpecialEnemyStates(now, dt);

        Iterator<Shot> si = shots.iterator();
        while (si.hasNext()) {
            Shot s = si.next();
            s.y += s.v * dt;
            if (s.y < 0.08f) {
                si.remove();
                continue;
            }
            if (hitShield(s)) {
                si.remove();
                continue;
            }
            if (boneX >= 0 && Math.abs(s.x - boneX) < 0.038f && Math.abs(s.y - boneY) < 0.034f) {
                si.remove();
                addBlast(boneX, boneY, gold, false, now);
                boneDrops.add(new BoneDrop(boneX, boneY, boneValue));
                boneX = -1f;
                lastBone = now;
                continue;
            }
            if (mouseX >= 0 && Math.abs(s.x - mouseX) < 0.038f && Math.abs(s.y - mouseY) < 0.034f) {
                si.remove();
                addBlast(mouseX, mouseY, mint, false, now);
                parachuteCats.add(new ParachuteCat(mouseX, mouseY));
                mouseX = -1f;
                lastMouse = now;
                continue;
            }
            boolean hit = false;
            Iterator<Enemy> ei = enemies.iterator();
            while (ei.hasNext()) {
                Enemy e = ei.next();
                if (isSpecialEnemyAnimating(e)
                        || (e.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(e, now))) continue;
                if (Math.abs(s.x - e.x) < 0.027f && Math.abs(s.y - e.y) < 0.035f) {
                    hit = true;
                    if (e.specialType == SPECIAL_GRAVITY) {
                        beginGravityFall(e, now);
                        break;
                    }
                    if (e.specialType == SPECIAL_PHANTOM) {
                        beginPhantomDeath(e, now);
                        break;
                    }
                    damageEnemy(e, 1, now);
                    e.flashUntil = now + 110L;
                    if (e.hp <= 0) {
                        ei.remove();
                        if (e.isBoss) spawnBossDeathSparks(e, now);
                        addBlast(e.x, e.y, rowColours[e.row], false, now);
                    }
                    break;
                }
            }
            if (hit) si.remove();
        }

        if (now - lastEnemyShot > 950L && !enemies.isEmpty()) {
            ArrayList<Enemy> activeDemoEnemies = new ArrayList<>();
            for (Enemy e : enemies) {
                if (!isSpecialEnemyAnimating(e)) activeDemoEnemies.add(e);
            }
            if (!activeDemoEnemies.isEmpty()) {
                Enemy e = activeDemoEnemies.get(random.nextInt(activeDemoEnemies.size()));
                dogShots.add(new Shot(e.x, e.y + 0.03f, enemyShotSpeed));
            }
            lastEnemyShot = now;
        }
        Iterator<Shot> di = dogShots.iterator();
        while (di.hasNext()) {
            Shot s = di.next();
            s.y += s.v * dt;
            if (s.y > 0.96f) {
                di.remove();
                continue;
            }
            if (hitShield(s)) {
                di.remove();
                continue;
            }
            if (Math.abs(s.x - playerX) < 0.034f && Math.abs(s.y - playerY) < 0.034f) {
                di.remove();
                if (now - hitAt >= CHARLIE_HIT_MS) {
                    hitAt = now;
                    addBlast(playerX, playerY, 0, true, now);
                }
            }
        }

        if (boneX < 0 && boneDrops.isEmpty() && now - lastBone > 7500L) {
            boneDir = random.nextBoolean() ? 1f : -1f;
            boneX = (boneDir > 0) ? -0.05f : 1.05f;
            bonePhase = random.nextFloat() * 6.2832f;
            boneSpeed = 0.00022f;
            boneValue = 200;
            lastBone = now;
        }
        if (boneX >= 0) {
            boneX += boneDir * boneSpeed * dt;
            boneY = BONE_TOP_Y + (float) Math.sin(now * 0.0075f + bonePhase) * 0.022f;
            if ((boneDir > 0 && boneX > 1.06f) || (boneDir < 0 && boneX < -0.06f)) {
                boneX = -1f;
                lastBone = now;
            }
        }

        Iterator<BoneDrop> bi = boneDrops.iterator();
        while (bi.hasNext()) {
            BoneDrop d = bi.next();
            d.vy = Math.min(0.00056f, d.vy + 0.00000055f * dt);
            d.y += d.vy * dt;
            d.x += (float) Math.sin(now * 0.008f + d.seed) * 0.00014f * dt;
            d.x = Math.max(0.06f, Math.min(0.94f, d.x));
            float sz = Math.min(w, h) * 0.033f;
            if (!charlieDown(now)
                    && Math.abs(d.x - playerX) * w < sz * 1.9f
                    && Math.abs(d.y - playerY) < 0.055f) {
                addBlast(d.x, d.y, mint, false, now);
                bi.remove();
                continue;
            }
            if (d.y > 0.96f) bi.remove();
        }

        Iterator<ShieldDrop> sdi = shieldDrops.iterator();
        while (sdi.hasNext()) {
            ShieldDrop sd = sdi.next();
            sd.y += sd.vy * dt;
            if (sd.y > 0.96f) sdi.remove();
        }

        Iterator<ParachuteCat> pci = parachuteCats.iterator();
        while (pci.hasNext()) {
            ParachuteCat pc = pci.next();
            pc.y += pc.vy * dt;
            float sz = Math.min(w, h) * 0.033f;
            if (!charlieDown(now)
                    && Math.abs(pc.x - playerX) * w < sz * 2.0f
                    && Math.abs(pc.y - playerY) < 0.06f) {
                addBlast(pc.x, pc.y, mint, false, now);
                pci.remove();
                continue;
            }
            if (pc.y > 0.96f) pci.remove();
        }

        updatePopups(dt);

        boolean reachedLow = false;
        for (Enemy e : enemies) {
            if (!isSpecialEnemyAnimating(e) && e.y > 0.72f) {
                reachedLow = true;
                break;
            }
        }
        if (enemies.isEmpty() || reachedLow) {
            demoWave = (demoWave % 4) + 1;
            int savedWave = wave;
            wave = demoWave;
            makeWave(false);
            wave = savedWave;
        }
    }

    private void addPopup(float x, float y, String text, int colour) {
        popups.add(new Popup(x, y, text, colour, 850f));
    }

    private void triggerShake(long now, float power) {
        shakeAt = now;
        shakePower = power;
    }

    private void updateRottweilerShoulderSlam(Enemy e, long now) {
        if (e.rottweilerSlamStartAt == 0L) {
            e.rottweilerSlamStartAt = now + 1350L;
            return;
        }
        if (now < e.rottweilerSlamStartAt) return;
        long elapsed = now - e.rottweilerSlamStartAt;
        int cycle = (int) (elapsed / ROTTWEILER_SLAM_CYCLE_MS);
        long cycleAge = elapsed % ROTTWEILER_SLAM_CYCLE_MS;
        if (cycleAge >= ROTTWEILER_SLAM_IMPACT_AT
                && cycleAge < ROTTWEILER_SLAM_IMPACT_AT + 260L
                && e.rottweilerSlamCycle != cycle) {
            e.rottweilerSlamCycle = cycle;
            float power = e.hp / (float) Math.max(1, e.maxHp) < .35f ? 2.15f : 1.72f;
            triggerShake(now, power);
            spawnBossSparks(e.x, e.y + .055f, 46, now, gold);
            for (int i = 0; i < 38; i++) {
                float angle = (float) (Math.PI * 2.0 * i / 38.0)
                        + (random.nextFloat() - .5f) * .34f;
                float speed = .00015f + random.nextFloat() * .00023f;
                int colour = i % 3 == 0 ? white
                        : (i % 2 == 0 ? gold : Color.rgb(255, 105, 35));
                addEnemyParticle(e.x + (float) Math.cos(angle) * .055f,
                        e.y + .045f + (float) Math.sin(angle) * .035f,
                        (float) Math.cos(angle) * speed,
                        (float) Math.sin(angle) * speed - .000045f,
                        560f + random.nextInt(260),
                        .0030f + random.nextFloat() * .0032f, colour);
            }
            // Larger, heavier-looking fragments give the slam a physical debris kick.
            for (int i = 0; i < 10; i++) {
                float angle = (float) (Math.PI * 2.0 * i / 10.0)
                        + (random.nextFloat() - .5f) * .28f;
                float speed = .00020f + random.nextFloat() * .00022f;
                int debris = i % 3 == 0 ? Color.rgb(185, 194, 207)
                        : (i % 2 == 0 ? gold : Color.rgb(255, 116, 48));
                addEnemyParticle(e.x + (float) Math.cos(angle) * .045f,
                        e.y + .065f + (float) Math.sin(angle) * .025f,
                        (float) Math.cos(angle) * speed,
                        (float) Math.sin(angle) * speed - .000075f,
                        680f + random.nextInt(260),
                        .0060f + random.nextFloat() * .0030f, debris);
            }
            // The slam wave can strike the bonus bone crossing the upper playfield.
            // It is knocked out exactly like a player-shot hit and still drops its normal reward.
            if (boneX >= 0f && Math.abs(boneX - e.x) < .43f
                    && Math.abs(boneY - (e.y + .025f)) < .14f) {
                float hitX = boneX;
                float hitY = boneY;
                addBlast(hitX, hitY, gold, true, now);
                spawnBossSparks(hitX, hitY, 18, now, gold);
                dropNormalBonusBoneReward(hitX, hitY, now);
                boneX = -1f;
                lastBone = now;
            }
            if (mouseX >= 0f && Math.abs(mouseX - e.x) < .43f
                    && Math.abs(mouseY - (e.y + .025f)) < .14f) {
                float hitX = mouseX;
                float hitY = mouseY;
                addBlast(hitX, hitY, mint, true, now);
                spawnBossSparks(hitX, hitY, 18, now, mint);
                parachuteCats.add(new ParachuteCat(hitX, hitY));
                addPopup(hitX, hitY - .02f, "PARACHUTE CAT!", mint);
                playSound(PRIO_NOTE, SND_BONE_APPEAR);
                mouseX = -1f;
                lastMouse = now;
            }
        }
    }

    /** Damages the first shield the bullet touches; removes the shield at zero hit points. */
    private boolean hitShield(Shot s) {
        for (int i = 0; i < shields.size(); i++) {
            Shield shield = shields.get(i);
            if (shield.hp > 0 && Math.abs(s.x - shield.x) < shield.width * .52f
                    && s.y > shield.y && s.y < shield.y + shield.height) {
                shield.hp--;
                if (shield.hp <= 0) shields.remove(i);
                return true;
            }
        }
        return false;
    }

    private void loseLife(long now) {
        if (touchInvincible) return;
        lives--;
        hitAt = now;
        overchargeUntil = 0L;
        addBlast(playerX, playerY, 0, true, now);
        triggerShake(now, 1.0f);
        if (lives <= 0) {
            lives = 0;
            charlieGone = true;
            allLivesLostAt = now;
            mode = MODE_ALL_LIVES_LOST;
            playSound(PRIO_OVER, SND_OVER);
        } else {
            playSound(PRIO_LIFE, SND_LIFE);
        }
    }

    /** Moves to 3-letter Top-10 entry if qualified, or directly to Game Over. */
    private void finishRun(long now) {
        if (mode != MODE_PLAYING && mode != MODE_ALL_LIVES_LOST) return;
        if (testRun) touchInvincible = false;
        if (!testRun && qualifiesForTop10(score)) {
            entryLetters[0] = 'A';
            entryLetters[1] = 'A';
            entryLetters[2] = 'A';
            entryTouched[0] = false;
            entryTouched[1] = false;
            entryTouched[2] = false;
            entrySlot = 0;
            nameEntryAt = now;
            mode = MODE_NAME_ENTRY;
            playSound(PRIO_NOTE, SND_BONE);
        } else {
            gameOverAt = now;
            mode = MODE_GAME_OVER;
        }
    }

    /** True while Charlie is destroyed or hidden inside his explosion. */
    private boolean charlieDown(long now) {
        return charlieGone || now - hitAt < CHARLIE_HIDE_MS;
    }

    /** Charlie is hidden during the blast, then blinks until the hit animation ends. */
    private boolean charlieVisible(long now) {
        if (charlieGone) return false;
        long since = now - hitAt;
        if (since >= CHARLIE_HIT_MS) return true;
        return since >= CHARLIE_HIDE_MS && ((now / 90) & 1) == 0;
    }

    private void addBlast(float x, float y, int colour, boolean big, long now) {
        blasts.add(new Blast(x, y, colour, big, now, random.nextFloat() * 6.2832f, false));
    }

    // ------------------------------------------------------------------ audio

    private void startAudio() {
        if (audioThread != null) return;
        try {
            HandlerThread t = new HandlerThread("arcade-audio") {
                @Override public void run() {
                    try { super.run(); }
                    finally { releaseTone(); }
                }
            };
            t.start();
            Looper lp = t.getLooper();
            if (lp == null) { t.quit(); return; }
            audioHandler = new Handler(lp, audioCallback);
            audioThread = t;
            audioHandler.sendEmptyMessage(MSG_INIT);
        } catch (RuntimeException e) {
            audioThread = null; audioHandler = null;
        }
    }

    private void stopAudio() {
        Handler hd = audioHandler; HandlerThread th = audioThread;
        audioHandler = null; audioThread = null; soundUntil = 0;
        if (hd != null) hd.removeCallbacksAndMessages(null);
        if (th != null) th.quit();
    }

    private void releaseTone() {
        ToneGenerator t = tone; tone = null;
        if (t != null) {
            try { t.stopTone(); t.release(); } catch (RuntimeException e) { /* ignore */ }
        }
    }

    private void stopSounds() {
        Handler hd = audioHandler; soundUntil = 0;
        if (hd != null) { hd.removeMessages(MSG_TONE); hd.sendEmptyMessage(MSG_STOP); }
    }

    /** Queues a sound; a quieter sound never cuts off a more important one that is still playing. */
    private void playSound(int prio, int[] seq) {
        if (soundMuted) return;
        Handler hd = audioHandler;
        if (hd == null) return;
        long now = SystemClock.uptimeMillis();
        if (now < soundUntil && prio < soundPrio) return;
        hd.removeMessages(MSG_TONE);
        long t = now;
        for (int i = 0; i + 2 < seq.length; i += 3) {
            hd.sendMessageAtTime(hd.obtainMessage(MSG_TONE, seq[i], seq[i + 1]), t);
            t += seq[i + 2];
        }
        soundUntil = t; soundPrio = prio;
    }

    // ---------------------------------------------------------------- drawing

    private boolean hasActiveBoss() {
        if (mode != MODE_PLAYING && mode != MODE_ALL_LIVES_LOST) return false;
        for (Enemy e : enemies) {
            if (e.isBoss) return true;
        }
        return false;
    }

    private void drawBackdrop(Canvas c, int w, int h, long now) {
        boolean bossWarp = hasActiveBoss();

        float moonX = w * 0.88f, moonY = h * 0.16f, moonR = Math.min(w, h) * 0.034f;
        p.setColor(withAlpha(Color.rgb(95, 145, 230), 42));
        c.drawCircle(moonX, moonY, moonR * 1.45f, p);
        p.setColor(Color.rgb(28, 44, 86));
        c.drawCircle(moonX, moonY, moonR, p);
        p.setColor(navy);
        c.drawCircle(moonX - moonR * 0.35f, moonY - moonR * 0.2f, moonR * 0.88f, p);

        if (bossWarp) {
            float vx = w * 0.5f;
            float vy = h * 0.36f;
            float maxDist = (float) Math.hypot(w * 0.65f, h * 0.72f);
            for (int i = 0; i < 68; i++) {
                double angle = (i * 2.3999632) + ((i % 7) * 0.13);
                float cosA = (float) Math.cos(angle);
                float sinA = (float) Math.sin(angle);
                float speed = 0.00055f + (i % 5) * 0.00014f;
                float phase = ((now * speed) + (i * 0.173f)) % 1.0f;
                float rHead = 14f + (phase * phase) * maxDist;
                float streakLen = 8f + (phase * phase) * (maxDist * 0.16f);
                float rTail = Math.max(10f, rHead - streakLen);

                float x1 = vx + cosA * rTail;
                float y1 = vy + sinA * rTail;
                float x2 = vx + cosA * rHead;
                float y2 = vy + sinA * rHead;

                int alpha = (int) (35 + 115 * Math.sin(phase * Math.PI));
                int col = (i % 4 == 0) ? Color.rgb(155, 200, 255)
                        : (i % 4 == 1) ? Color.rgb(115, 155, 225)
                        : Color.rgb(90, 125, 195);
                p.setColor(withAlpha(col, alpha));
                p.setStrokeWidth(1.2f + phase * 1.6f);
                c.drawLine(x1, y1, x2, y2, p);
            }
        } else {
            for (int i = 0; i < 64; i++) {
                boolean nearLayer = (i % 3 == 0);
                float drift = (now * (nearLayer ? 0.0045f : 0.0018f)) % w;
                float baseX = (i * 97 % 997) / 997f * w;
                float x = (baseX + drift) % w;
                float y = (i * 173 % 733) / 733f * h * 0.85f;
                int twinkle = 115 + (int) (110 * Math.sin(now * 0.004f + i * 1.3f));
                int starCol = nearLayer ? Color.rgb(175, 208, 255) : Color.rgb(112, 146, 212);
                p.setColor(withAlpha(starCol, twinkle));
                float r = nearLayer ? 2.4f : 1.4f;
                c.drawCircle(x, y, r, p);
                if (nearLayer && twinkle > 195) {
                    p.setColor(withAlpha(white, (twinkle - 170) * 2));
                    p.setStrokeWidth(1.1f);
                    c.drawLine(x - r * 2.1f, y, x + r * 2.1f, y, p);
                    c.drawLine(x, y - r * 2.1f, x, y + r * 2.1f, p);
                }
            }
        }

        float groundY = h * 0.935f;
        p.setColor(Color.rgb(28, 52, 98));
        p.setStrokeWidth(2.4f);
        c.drawLine(w * 0.02f, groundY, w * 0.98f, groundY, p);
    }

    /** Renders the live attract-mode game slightly dimmed so menu & leaderboard text pops cleanly. */
    private void drawDemoBackground(Canvas c, int w, int h, long now) {
        for (Shield s : shields) drawShield(c, s, w, h);
        for (Enemy e : enemies) drawDog(c, e, w, h, now);
        drawEnemyParticles(c, w, h);
        for (Shot s : shots) drawShot(c, s, w, h, gold, false);
        for (Shot s : dogShots) drawShot(c, s, w, h, coral, true);
        if (boneX >= 0) drawTopBone(c, boneX * w, boneY * h, now);
        if (mouseX >= 0) drawBonusMouse(c, mouseX * w, mouseY * h, now);
        for (BoneDrop d : boneDrops) drawBoneDrop(c, d, w, h, now);
        for (ShieldDrop sd : shieldDrops) drawShieldDrop(c, sd, w, h, now);
        for (ParachuteCat pc : parachuteCats) drawParachuteCat(c, pc, w, h, now);
        for (PowerDrop pd : powerDrops) drawPowerDrop(c, pd, w, h, now);
        for (PawBomb bomb : pawBombs) drawPawBomb(c, bomb, w, h, now);
        for (LightningStrike strike : lightningStrikes) drawLightningStrike(c, strike, w, h, now);
        if (charlieVisible(now)) drawCharlie(c, playerX * w, playerY * h, now);
        drawBlasts(c, w, h, now);

        p.setColor(withAlpha(navy, 145));
        c.drawRect(0, 0, w, h, p);
    }

    private void drawLeaderboardBehindMenu(Canvas c, int w, int h, long now) {
        float zoom = (mode == MODE_TITLE) ? getLeaderboardZoomProgress(now) : 0f;

        if (zoom > 0.005f) {
            int pw = Math.max(200, w / 3);
            int ph = Math.max(260, h / 3);
            if (lbZoomBmp == null || lbZoomBmp.getWidth() != pw || lbZoomBmp.getHeight() != ph) {
                lbZoomBmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
                lbZoomCanvas = new Canvas(lbZoomBmp);
            }
            lbZoomBmp.eraseColor(navy);
            lbZoomCanvas.drawColor(navy);
            drawBackdrop(lbZoomCanvas, pw, ph, now);
            renderLeaderboardContent(lbZoomCanvas, pw, ph, false, true);

            float fullW = w;
            float fullH = h;
            float baseW = w * 0.68f;
            float baseH = h * 0.42f;
            float curW = baseW + (fullW - baseW) * zoom;
            float curH = baseH + (fullH - baseH) * zoom;
            float baseCx = w * 0.5f;
            float baseCy = h * 0.24f;
            float cx = baseCx + (w * 0.5f - baseCx) * zoom;
            float cy = baseCy + (h * 0.5f - baseCy) * zoom;

            lbZoomDst.set(cx - curW * 0.5f, cy - curH * 0.5f, cx + curW * 0.5f, cy + curH * 0.5f);
            boolean oldFilter = p.isFilterBitmap();
            p.setFilterBitmap(false);
            c.drawBitmap(lbZoomBmp, null, lbZoomDst, p);
            p.setFilterBitmap(oldFilter);
            return;
        }

        renderLeaderboardContent(c, w, h, true, false);
    }

    private void renderLeaderboardContent(Canvas canvas, int w, int h, boolean withTitleBand, boolean pixelArtMode) {
        boolean oldAA = p.isAntiAlias();
        if (pixelArtMode) p.setAntiAlias(false);

        float titleSize = pixelArtMode
                ? Math.max(11f, h * 0.044f)
                : Math.max(16f, h * 0.034f);
        float firstSize = pixelArtMode
                ? Math.max(13f, h * 0.052f)
                : Math.max(19f, Math.min(w * 0.048f, h * 0.040f));
        float otherSize = pixelArtMode
                ? Math.max(8f, h * 0.033f)
                : Math.max(12f, Math.min(w * 0.031f, h * 0.024f));

        float titleY = pixelArtMode ? (h * 0.085f + titleSize * 0.45f) : (h * 0.072f);
        float firstScoreY = titleY + firstSize * 1.45f + h * 0.028f;
        float secondScoreY = firstScoreY + otherSize * 1.55f + h * 0.016f;
        float otherRowStep = Math.max(otherSize * 1.48f, h * (pixelArtMode ? 0.068f : 0.041f));

        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(blue);
        p.setTextSize(titleSize);
        canvas.drawText("TOP 10 SCORES", w * 0.5f, titleY, p);

        int count = Math.min(10, leaderboard.size());
        for (int i = 0; i < count; i++) {
            ScoreEntry entry = leaderboard.get(i);
            float y = (i == 0)
                    ? firstScoreY
                    : secondScoreY + (i - 1) * otherRowStep;
            boolean isLatest = (latestEntryInitials != null
                    && entry.score == latestEntryScore
                    && latestEntryInitials.equals(entry.initials)
                    && latestEntryDiff != null
                    && latestEntryDiff.equals(entry.difficulty));

            p.setColor(i == 0 ? gold : (isLatest ? mint : white));
            p.setTextSize(i == 0 ? firstSize : otherSize);
            String badge = isLatest ? "  *NEW*" : "";
            String line = formatOrdinal(i + 1) + ".  " + entry.score + "  "
                    + entry.initials + "  " + entry.difficulty + badge;
            canvas.drawText(line, w * 0.5f, y, p);
        }

        if (withTitleBand) {
            p.setColor(withAlpha(navy, 110));
            canvas.drawRect(0, h * 0.69f, w, h * 0.90f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
        p.setAntiAlias(oldAA);
    }

    private void drawTitleCard(Canvas c, int w, int h) {
        float cx = w * 0.5f, cy = h * 0.745f;

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(gold);
        p.setTextSize(Math.max(18f, Math.min(w * 0.064f, h * 0.050f)));
        c.drawText("CHARLIE'S BARK BLASTERS", cx, cy - h * 0.085f, p);

        p.setTypeface(Typeface.create("cursive", Typeface.NORMAL));
        p.setColor(mint);
        p.setTextSize(Math.max(17f, Math.min(w * 0.034f, h * 0.030f)));
        c.drawText("by Mark Hollis", cx, cy - h * 0.040f, p);

        p.setTypeface(condensedBold);
        p.setColor(white);
        p.setTextSize(Math.max(13f, Math.min(w * 0.035f, h * 0.024f)));
        c.drawText("PRESS OK FOR DIFFICULTY  -  UP FOR HIGH SCORES", cx, cy + h * 0.018f, p);

        p.setColor(mint);
        p.setTextSize(Math.max(12f, Math.min(w * 0.031f, h * 0.021f)));
        String sndLabel = soundMuted ? "SOUND: OFF (L/R)" : "SOUND: ON (L/R)";
        c.drawText("BONES & MICE DROP BONUSES  -  " + sndLabel, cx, cy + h * 0.068f, p);

        p.setColor(gold);
        p.setTextSize(Math.max(11f, Math.min(w * 0.027f, h * 0.018f)));
        c.drawText("STORED WEAPONS: DOWN TO SELECT  -  LEFT / RIGHT TO CHOOSE  -  OK TO USE",
                cx, cy + h * 0.108f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawDifficultyCard(Canvas c, int w, int h) {
        float cx = w * 0.5f, cy = h * 0.66f;
        float halfW = w * 0.43f, halfH = h * 0.22f;

        p.setColor(0xF505091B);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 16f, 16f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(blue);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 16f, 16f, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(gold);
        p.setTextSize(Math.max(18f, h * 0.044f));
        c.drawText("SELECT DIFFICULTY", cx, cy - h * 0.135f, p);

        float itemStart = cy - h * 0.055f;
        float itemStep = h * 0.065f;
        for (int i = 0; i < 3; i++) {
            boolean selected = (i == diffCursor);
            float iy = itemStart + i * itemStep;
            if (selected) {
                p.setColor(withAlpha(gold, 45));
                c.drawRoundRect(cx - halfW * 0.85f, iy - h * 0.028f,
                        cx + halfW * 0.85f, iy + h * 0.018f, 8f, 8f, p);
            }
            p.setColor(selected ? gold : white);
            p.setTextSize(Math.max(16f, h * 0.034f));
            String prefix = selected ? "> " : "  ";
            c.drawText(prefix + DIFF_UPPER[i], cx, iy, p);
        }

        p.setColor(mint);
        p.setTextSize(Math.max(12f, h * 0.022f));
        String sndTag = soundMuted ? "MUTED" : "SOUND ON";
        c.drawText(DIFF_DESCS[diffCursor] + "  -  " + sndTag + " (L/R)", cx, cy + h * 0.175f, p);
        if (touchMode) {
            p.setColor(withAlpha(Color.rgb(55, 85, 135), 225));
            c.drawRoundRect(w * 0.795f, h * 0.075f, w * 0.965f, h * 0.155f, 10f, 10f, p);
            p.setColor(white);
            p.setTextSize(Math.max(13f, h * 0.027f));
            c.drawText("BACK", w * 0.88f, h * 0.127f, p);
            p.setColor(withAlpha(mint, 210));
            c.drawRoundRect(w * 0.37f, h * 0.805f, w * 0.63f, h * 0.875f, 10f, 10f, p);
            p.setColor(navy);
            p.setTextSize(Math.max(14f, h * 0.029f));
            c.drawText("START", w * 0.5f, h * 0.852f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawPauseOverlay(Canvas c, int w, int h) {
        p.setColor(0xC805091B);
        c.drawRect(0, 0, w, h, p);

        float cx = w * 0.5f, cy = h * 0.5f;
        float halfW = w * 0.39f, halfH = h * (testRun ? 0.37f : 0.24f);
        p.setColor(navy);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 16f, 16f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(gold);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 16f, 16f, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(gold);
        p.setTextSize(Math.max(22f, h * 0.052f));
        c.drawText("PAUSED", cx, cy - h * 0.205f, p);
        if (testRun) {
            String[] labels = {"RESUME", "TEST ITEMS", wave == GRAVITY_PHANTOM_WAVE ? "RESTART\nGRAVITY + PHANTOM" : "RESTART\nWAVE", "PLAY END\nSCENE", "EXIT TEST"};
            for (int i = 0; i < labels.length; i++) drawPauseTestTile(c, w, h, i, i == pauseCursor, labels[i]);
            p.setColor(mint);
            p.setTextSize(Math.max(11f, h * 0.018f));
            c.drawText("D-PAD: MOVE   OK: SELECT   BACK: RESUME   VOLUME MUTE: SOUND", cx, cy + h * 0.36f, p);
        } else {
            float optionSize = Math.max(17f, h * 0.034f);
            float firstY = cy + h * 0.015f;
            float secondY = cy + h * 0.105f;
            p.setTextSize(optionSize);
            p.setColor(pauseCursor == 0 ? gold : white);
            c.drawText((pauseCursor == 0 ? ">  " : "") + "RESUME", cx, firstY, p);
            p.setColor(pauseCursor == 1 ? gold : white);
            c.drawText((pauseCursor == 1 ? ">  " : "") + "RETURN TO TITLE", cx, secondY, p);
            p.setColor(mint);
            p.setTextSize(Math.max(11f, h * 0.019f));
            c.drawText("UP / DOWN: SELECT     OK: CONFIRM     BACK: RESUME", cx, cy + h * 0.17f, p);
            c.drawText("LEFT / RIGHT: " + (soundMuted ? "UNMUTE SOUND" : "MUTE SOUND"), cx, cy + h * 0.225f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawNameEntryScreen(Canvas c, int w, int h, long now) {
        p.setColor(0xE805091B);
        c.drawRect(0, 0, w, h, p);

        float cx = w * 0.5f, cy = h * 0.5f;
        float halfW = w * 0.44f, halfH = h * 0.25f;

        p.setColor(navy);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 18f, 18f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(gold);
        c.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 18f, 18f, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);

        p.setColor(gold);
        p.setTextSize(Math.max(18f, Math.min(w * 0.06f, h * 0.048f)));
        c.drawText("CONGRATULATIONS! TOP 10", cx, cy - h * 0.135f, p);

        p.setColor(white);
        p.setTextSize(Math.max(16f, Math.min(w * 0.048f, h * 0.036f)));
        c.drawText("Your Score - " + score + "pts", cx, cy - h * 0.065f, p);

        float boxW = Math.min(w * 0.11f, h * 0.075f);
        float boxH = boxW * 1.25f;
        float gap = boxW * 0.45f;
        float totalW = 3f * boxW + 2f * gap;
        float startX = cx - totalW * 0.5f;
        float boxTop = cy - h * 0.025f;

        boolean blink = ((now / 350) & 1) == 0;
        for (int i = 0; i < 3; i++) {
            float bx = startX + i * (boxW + gap);
            float bcx = bx + boxW * 0.5f;
            float bcy = boxTop + boxH * 0.5f;
            boolean active = (i == entrySlot);

            p.setColor(active ? Color.rgb(22, 36, 68) : Color.rgb(12, 20, 42));
            c.drawRoundRect(bx, boxTop, bx + boxW, boxTop + boxH, 8f, 8f, p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(active ? 3.5f : 2f);
            p.setColor(active ? gold : Color.rgb(90, 120, 170));
            c.drawRoundRect(bx, boxTop, bx + boxW, boxTop + boxH, 8f, 8f, p);
            p.setStyle(Paint.Style.FILL);

            if (active) {
                p.setColor(mint);
                p.setTextSize(Math.max(12f, boxH * 0.28f));
                c.drawText("^", bcx, boxTop - 4f, p);
                c.drawText("v", bcx, boxTop + boxH + boxH * 0.26f, p);
            }

            String glyph = entryTouched[i] ? String.valueOf(entryLetters[i]) : "_";
            p.setColor(active ? gold : white);
            p.setTextSize(Math.max(18f, boxH * 0.68f));
            c.drawText(glyph, bcx, bcy - (p.ascent() + p.descent()) * 0.5f, p);

            if (active && blink) {
                p.setColor(gold);
                p.setStrokeWidth(2.5f);
                c.drawLine(bx + boxW * 0.2f, boxTop + boxH - 6f, bx + boxW * 0.8f, boxTop + boxH - 6f, p);
            }
        }

        p.setColor(mint);
        p.setTextSize(Math.max(14f, Math.min(w * 0.042f, h * 0.030f)));
        c.drawText(formatInitials(entryLetters, entryTouched), cx, boxTop + boxH + h * 0.068f, p);

        p.setColor(Color.rgb(175, 195, 225));
        p.setTextSize(Math.max(11f, Math.min(w * 0.028f, h * 0.020f)));
        c.drawText("UP/DN A-Z  -  L/R SLOT  -  OK NEXT  -  BACK DONE", cx, cy + h * 0.215f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawHud(Canvas c, int w, int h, long now) {
        p.setColor(withAlpha(navy, 165));
        c.drawRect(0f, 0f, w, h * .076f, p);

        p.setColor(blue);
        p.setTextSize(Math.max(18, h * .034f));
        p.setTypeface(condensedBold);
        c.drawText("SCORE  " + score, w * .035f, h * .062f, p);
        c.drawText("BEST  " + highScore, w * .38f, h * .062f, p);
        c.drawText("WAVE  " + wave, w * .68f, h * .062f, p);

        float statusX = w * .035f;
        if (isShieldActive(now)) {
            long remSec = Math.max(1L, (shieldUntil - now + 999L) / 1000L);
            p.setColor(mint);
            p.setTextSize(Math.max(13f, h * .022f));
            c.drawText("SHIELD " + remSec + "S", statusX, h * .092f, p);
            statusX += w * .15f;
        }
        if (isOvercharged(now)) {
            long remSec = Math.max(1L, (overchargeUntil - now + 999L) / 1000L);
            p.setColor(gold); p.setTextSize(Math.max(13f, h * .022f));
            c.drawText("BOWTIE TWIN " + remSec + "S", statusX, h * .092f, p);
            statusX += w * .20f;
        }
        if (now < freezeUntil) {
            p.setColor(Color.rgb(130, 220, 255));
            p.setTextSize(Math.max(12f, h * .020f));
            c.drawText("FREEZE", statusX, h * .092f, p);
            statusX += w * .10f;
        }
        if (now < magnetUntil) {
            long remSec = Math.max(1L, (magnetUntil - now + 999L) / 1000L);
            p.setColor(mint);
            p.setTextSize(Math.max(12f, h * .020f));
            c.drawText("MAGNET " + remSec + "S", statusX, h * .092f, p);
            statusX += w * .15f;
        }
        if (now < scoreFrenzyUntil) {
            p.setColor(gold);
            p.setTextSize(Math.max(12f, h * .020f));
            c.drawText("SCORE 2X", statusX, h * .092f, p);
            statusX += w * .12f;
        }
        if (now < tripleShotUntil) {
            p.setColor(gold);
            p.setTextSize(Math.max(12f, h * .020f));
            c.drawText("TRIPLE PAW", statusX, h * .092f, p);
            statusX += w * .14f;
        }
        if (now < megaLaserUntil) {
            p.setColor(blue);
            p.setTextSize(Math.max(12f, h * .020f));
            c.drawText("MEGA LASER", statusX, h * .092f, p);
        }

        float r = Math.max(6f, h * .011f);
        for (int i = 0; i < lives; i++) {
            float lx = w * .88f + i * (r * 2.5f);
            float ly = h * .053f;
            p.setColor(outlineShadow);
            c.drawCircle(lx, ly, r + 1.5f, p);
            p.setColor(catBlack);
            c.drawCircle(lx, ly, r, p);
            drawTriangle(c, lx - r * 0.85f, ly - r * 0.4f, lx - r * 0.45f, ly - r * 1.45f, lx - r * 0.05f, ly - r * 0.65f);
            drawTriangle(c, lx + r * 0.05f, ly - r * 0.65f, lx + r * 0.45f, ly - r * 1.45f, lx + r * 0.85f, ly - r * 0.4f);
            p.setColor(catWhite);
            c.drawCircle(lx, ly + r * 0.35f, r * 0.45f, p);
        }
    }

    private void drawCheatBanner(Canvas c, int w, int h, long elapsed) {
        float t = elapsed / (float) CHEAT_BANNER_MS;
        int alpha = (t < 0.15f) ? (int) (255 * (t / 0.15f))
                : (t > 0.75f) ? (int) (255 * ((1f - t) / 0.25f)) : 255;
        boolean flash = ((elapsed / 110) & 1) == 0;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(withAlpha(flash ? mint : gold, alpha));
        p.setTextSize(Math.max(20f, h * 0.044f));
        c.drawText(cheatMessage, w * 0.5f, h * 0.52f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawWaveBanner(Canvas c, int w, int h, long elapsed) {
        float t = elapsed / (float) WAVE_BANNER_MS;
        int alpha = (t < 0.2f) ? (int) (255 * (t / 0.2f))
                : (t > 0.75f) ? (int) (255 * ((1f - t) / 0.25f)) : 255;
        boolean isBossWave = (wave >= 4 && wave % 4 == 0);
        boolean isGravityPhantomWave = wave == GRAVITY_PHANTOM_WAVE;
        String name = isBossWave ? "ALPHA HOUND BOSS WAVE!"
                : isGravityPhantomWave ? "GRAVITY & PHANTOM INVASION!"
                : WAVE_NAMES[(wave - 1) % WAVE_NAMES.length];
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(withAlpha(isBossWave ? coral : isGravityPhantomWave ? Color.rgb(175, 125, 255) : gold, alpha));
        p.setTextSize(Math.max(20f, h * 0.048f));
        c.drawText("WAVE " + wave, w * 0.5f, h * 0.54f, p);
        p.setColor(withAlpha(white, alpha));
        p.setTextSize(Math.max(14f, h * 0.025f));
        c.drawText(name + "  (" + DIFF_UPPER[difficulty] + ")", w * 0.5f, h * 0.58f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private Shader bossGlowShader(int colour, float radius) {
        // Quantised radii keep the cache small even while charge plumes expand.
        int radiusBucket = Math.max(1, Math.round(radius / 12f));
        long key = (((long) colour) << 32) ^ (radiusBucket & 0xffffffffL);
        Shader shader = bossGlowCache.get(key);
        if (shader == null) {
            float cachedRadius = radiusBucket * 12f;
            shader = new RadialGradient(0f, 0f, cachedRadius,
                    colour | 0xff000000, colour & 0x00ffffff, Shader.TileMode.CLAMP);
            bossGlowCache.put(key, shader);
        }
        return shader;
    }

    private void drawBossGlow(Canvas c, float x, float y, float radius, int colour, int alpha) {
        if (alpha <= 0 || radius <= 0f) return;
        Shader oldShader = p.getShader();
        int oldAlpha = p.getAlpha();
        Paint.Style oldStyle = p.getStyle();
        p.setShader(bossGlowShader(colour, radius));
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(Math.min(255, alpha));
        c.save();
        c.translate(x, y);
        c.drawCircle(0f, 0f, radius, p);
        c.restore();
        p.setShader(oldShader);
        p.setAlpha(oldAlpha);
        p.setStyle(oldStyle);
    }

    private static float rottweilerBark(long now, boolean enraged, float anticipation) {
        float osc = .5f + .5f * (float) Math.sin(now * (enraged ? .036f : .020f));
        float snap = osc * osc * osc;
        return mechClamp(.12f + .34f * snap + .30f * anticipation);
    }

    private void drawRottweilerAura(Canvas c, float x, float y, float s, long now, boolean enraged) {
        int col = enraged ? Color.rgb(255, 36, 56) : Color.rgb(255, 176, 44);
        float pulse = .5f + .5f * (float) Math.sin(now * (enraged ? .024f : .011f));
        drawBossGlow(c, x, y, s * (1.55f + .30f * pulse), col, (enraged ? 120 : 90) + (int) (70 * pulse));
        p.setStyle(Paint.Style.FILL);
        float spin = now * (enraged ? .0030f : .0014f);
        for (int k = 0; k < 8; k++) {
            float ang = k * (float) (Math.PI / 4) + spin;
            float ca = (float) Math.cos(ang);
            float sa = (float) Math.sin(ang);
            float len = s * ((k % 2 == 0 ? 1.62f : 1.42f) + .38f * pulse);
            float bx = x + ca * s * 1.02f;
            float by = y + sa * s * 1.02f;
            float px = -sa * s * .12f;
            float py = ca * s * .12f;
            p.setColor(withAlpha(col, (enraged ? 190 : 150) - (int) (40 * pulse)));
            drawTriangle(c, bx + px, by + py, bx - px, by - py, x + ca * len, y + sa * len);
        }
    }

    private void drawRottweilerBody(Canvas c, Enemy e, float x, float y, float s, long now,
                                    boolean flash, boolean enraged, float anticipation) {
        int fur = flash ? white : Color.rgb(28, 31, 43);
        int muzzle = flash ? white : Color.rgb(201, 114, 36);
        int muzzleDeep = flash ? white : Color.rgb(150, 78, 28);
        int silver = flash ? white : Color.rgb(207, 216, 220);
        int silverShade = flash ? white : Color.rgb(118, 128, 142);
        int nose = flash ? white : Color.rgb(17, 17, 17);
        int fireRed = flash ? gold : Color.rgb(255, 40, 20);
        float bark = rottweilerBark(now, enraged, anticipation);
        float jawTop = y + .46f * s + bark * .60f * s;
        float jawBottom = jawTop + .26f * s;
        float eyePulse = .5f + .5f * (float) Math.sin(now * (enraged ? .05f : .02f) + 1.3f);

        p.setStyle(Paint.Style.FILL);

        // Chest plate and gold/white reactor
        p.setColor(flash ? white : Color.rgb(46, 30, 40));
        c.drawRoundRect(x - .62f * s, y + .52f * s, x + .62f * s, y + 1.14f * s, .14f * s, .14f * s, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, s * .03f));
        p.setColor(withAlpha(gold, 200));
        c.drawRoundRect(x - .62f * s, y + .52f * s, x + .62f * s, y + 1.14f * s, .14f * s, .14f * s, p);
        p.setStyle(Paint.Style.FILL);
        float spin = now * .0030f;
        p.setColor(flash ? white : gold);
        c.drawCircle(x, y + .90f * s, s * .25f, p);
        p.setColor(white);
        for (int k = 0; k < 6; k++) {
            float ang = k * (float) (Math.PI / 3) + spin;
            float ca = (float) Math.cos(ang);
            float sa = (float) Math.sin(ang);
            float bx = x + ca * s * .10f;
            float by = y + .90f * s + sa * s * .10f;
            drawTriangle(c, bx - sa * s * .03f, by + ca * s * .03f, bx + sa * s * .03f, by - ca * s * .03f,
                    x + ca * s * .20f, y + .90f * s + sa * s * .20f);
        }
        p.setColor(flash ? white : gold);
        c.drawCircle(x, y + .90f * s, s * .08f, p);

        // Large metallic silver-grey ears
        for (int side = -1; side <= 1; side += 2) {
            p.setColor(silver);
            fillMechPoly(c, x + side * .78f * s, y - .36f * s,
                    x + side * 1.66f * s, y - .98f * s,
                    x + side * .94f * s, y + .22f * s);
            p.setColor(silverShade);
            fillMechPoly(c, x + side * .86f * s, y - .28f * s,
                    x + side * 1.42f * s, y - .84f * s,
                    x + side * .92f * s, y + .10f * s);
        }

        // Skull
        p.setColor(fur);
        c.drawCircle(x, y - .05f * s, .88f * s, p);

        // Brow plates
        p.setColor(flash ? white : Color.rgb(14, 16, 24));
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .62f * s, y - .44f * s,
                    x + side * .08f * s, y - .30f * s,
                    x + side * .08f * s, y - .22f * s,
                    x + side * .62f * s, y - .34f * s);
        }

        // Fiery red eyes with pulsing glow
        for (int side = -1; side <= 1; side += 2) {
            float ex = x + side * .34f * s;
            float ey = y - .18f * s;
            drawBossGlow(c, ex, ey, s * (.30f + .06f * eyePulse),
                    flash ? gold : Color.rgb(255, 60, 20), 150 + (int) (90 * eyePulse));
            p.setStyle(Paint.Style.FILL);
            p.setColor(fireRed);
            c.drawOval(ex - .17f * s, ey - .13f * s, ex + .17f * s, ey + .13f * s, p);
            p.setColor(flash ? white : Color.rgb(255, 150, 40));
            c.drawOval(ex - .08f * s, ey - .06f * s, ex + .08f * s, ey + .06f * s, p);
            p.setColor(white);
            c.drawCircle(ex, ey, s * .03f, p);
        }

        // Broad orange-brown muzzle and black nose
        p.setColor(muzzle);
        c.drawOval(x - .58f * s, y - .10f * s, x + .58f * s, y + .52f * s, p);
        p.setColor(muzzleDeep);
        c.drawOval(x - .40f * s, y - .14f * s, x + .40f * s, y + .06f * s, p);
        p.setColor(nose);
        c.drawRoundRect(x - .22f * s, y - .02f * s, x + .22f * s, y + .22f * s, .10f * s, .10f * s, p);

        // Mouth cavity, tongue, lower jaw (barks open wide)
        p.setColor(flash ? white : Color.rgb(58, 8, 16));
        c.drawOval(x - .44f * s, y + .40f * s, x + .44f * s, jawTop + .08f * s, p);
        p.setColor(flash ? white : Color.rgb(200, 60, 80));
        c.drawOval(x - .20f * s, jawTop - .02f * s, x + .20f * s, jawTop + .16f * s, p);
        p.setColor(muzzleDeep);
        fillMechPoly(c, x - .44f * s, jawTop, x + .44f * s, jawTop,
                x + .38f * s, jawBottom, x - .38f * s, jawBottom);

        // Lower fangs and small teeth rising from the jaw
        p.setColor(white);
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .40f * s, jawTop + .06f * s,
                    x + side * .26f * s, jawTop + .06f * s,
                    x + side * .31f * s, jawTop - .20f * s);
        }
        for (int i = -1; i <= 1; i++) {
            float tx = x + i * .14f * s;
            fillMechPoly(c, tx - .04f * s, jawTop + .06f * s, tx + .04f * s, jawTop + .06f * s,
                    tx, jawTop - .10f * s);
        }

        // Upper fangs and small teeth hanging from the muzzle
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .40f * s, y + .42f * s,
                    x + side * .26f * s, y + .42f * s,
                    x + side * .33f * s, y + .86f * s);
        }
        for (int i = -1; i <= 1; i++) {
            float tx = x + i * .14f * s;
            fillMechPoly(c, tx - .04f * s, y + .42f * s, tx + .04f * s, y + .42f * s,
                    tx, y + .58f * s);
        }
    }

    private void drawRottweilerDetails(Canvas c, Enemy e, float x, float y, float s, long now,
                                       float anticipation, boolean enraged) {
        float anim = (float) Math.sin(now * (enraged ? .022f : .012f));
        float slamAge = e.rottweilerSlamStartAt > 0L
                ? (float) ((now - e.rottweilerSlamStartAt) % ROTTWEILER_SLAM_CYCLE_MS) : -1f;
        float lift = slamAge < 0f ? 0f
                : slamAge < 1050f ? smoothStep(slamAge / 1050f)
                : slamAge < ROTTWEILER_SLAM_IMPACT_AT ? 1f
                : slamAge < ROTTWEILER_SLAM_IMPACT_AT + 195f
                ? 1f - smoothStep((slamAge - ROTTWEILER_SLAM_IMPACT_AT) / 195f) * 1.18f
                : slamAge < ROTTWEILER_SLAM_IMPACT_AT + 560f
                ? -.30f * (1f - smoothStep((slamAge - ROTTWEILER_SLAM_IMPACT_AT - 195f) / 365f))
                : 0f;
        float slamDrop = slamAge >= ROTTWEILER_SLAM_IMPACT_AT
                && slamAge < ROTTWEILER_SLAM_IMPACT_AT + 270f
                ? (float) Math.sin(Math.PI * (slamAge - ROTTWEILER_SLAM_IMPACT_AT) / 270f) : 0f;

        drawRottweilerPauldrons(c, x, y, s, anim, lift, slamDrop, enraged);
        drawRottweilerImpactRing(c, x, y, s, slamAge, now);
        drawRottweilerForearmMotion(c, e, x, y, s, now);

        // Reactor bloom
        float pulse = .5f + .5f * (float) Math.sin(now * (enraged ? .050f : .015f));
        drawBossGlow(c, x, y + .90f * s, s * (enraged ? .62f + .18f * pulse : .42f + .14f * pulse),
                enraged ? Color.rgb(255, 55, 38) : gold, enraged ? 175 + (int) (80 * pulse) : 110 + (int) (100 * pulse));

        // Embers spitting from the jaw during a bark
        float bark = rottweilerBark(now, enraged, anticipation);
        if (bark > .40f) {
            p.setStyle(Paint.Style.FILL);
            for (int k = 0; k < 4; k++) {
                float ph = (now * .0025f + k * .25f) % 1f;
                float px = x + (k - 1.5f) * .22f * s;
                float py = y + .80f * s - ph * .9f * s;
                p.setColor(withAlpha(gold, (int) (220f * (1f - ph))));
                c.drawCircle(px, py, s * (.02f + .03f * (1f - ph)), p);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawRottweilerPauldrons(Canvas c, float x, float y, float s,
                                         float anim, float lift, float slamDrop, boolean enraged) {
        float settle = Math.max(0f, -lift) * .42f * s;
        float plateOffset = -s * .43f * lift + s * .92f * slamDrop + settle;
        float telescope = -lift * .16f * s + slamDrop * .30f * s;
        float swing = anim * (enraged ? 5.2f : 3.4f) + slamDrop * 5.5f;
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.translate(x + side * s * 1.08f, y - s * .28f + plateOffset);
            c.rotate(side * (-15f - 12f * slamDrop) + swing);

            // Gold strap linking pauldron to torso
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, s * .05f));
            p.setColor(withAlpha(gold, 120 + (int) (120 * lift)));
            c.drawLine(-side * s * .14f, s * .46f - plateOffset, -side * s * .14f, s * .13f, p);

            // Three telescoping armour layers, gold-edged
            for (int layer = 0; layer < 3; layer++) {
                float top = (layer == 0 ? -.36f : layer == 1 ? -.14f : .10f) * s + (layer - 1) * telescope;
                float half = (layer == 1 ? .38f : .31f) * s;
                float bottom = top + .21f * s;
                p.setStyle(Paint.Style.FILL);
                p.setColor(layer == 1 ? Color.rgb(96, 46, 52) : Color.rgb(60, 34, 44));
                c.drawRoundRect(-half, top, half, bottom, .08f * s, .08f * s, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.5f, s * .028f));
                p.setColor(withAlpha(gold, 225));
                c.drawRoundRect(-half, top, half, bottom, .08f * s, .08f * s, p);
                p.setColor(withAlpha(white, 70));
                c.drawLine(-half * .8f, top + .05f * s, half * .8f, top + .05f * s, p);

                // Metallic outward spikes on the outer edges
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.rgb(190, 200, 214));
                if (layer == 0) {
                    fillMechPoly(c, side * half, top + .03f * s, side * half, top + .17f * s,
                            side * (half + .26f * s), top + .10f * s);
                } else if (layer == 2) {
                    fillMechPoly(c, side * half, bottom - .17f * s, side * half, bottom - .03f * s,
                            side * (half + .24f * s), bottom + .08f * s);
                }
            }

            // Central tall metallic spike on the middle layer (two-tone for sheen)
            p.setStyle(Paint.Style.FILL);
            float midTop = -.14f * s + telescope * 0f;
            p.setColor(Color.rgb(214, 223, 234));
            fillMechPoly(c, -.10f * s, midTop, 0f, midTop, 0f, midTop - .46f * s);
            p.setColor(Color.rgb(124, 134, 150));
            fillMechPoly(c, 0f, midTop, .10f * s, midTop, 0f, midTop - .46f * s);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawRottweilerImpactRing(Canvas c, float x, float y, float s,
                                             float slamAge, long now) {
        if (slamAge < ROTTWEILER_SLAM_IMPACT_AT
                || slamAge > ROTTWEILER_SLAM_IMPACT_AT + 520f) return;
        float age = slamAge - ROTTWEILER_SLAM_IMPACT_AT;
        float progress = age / 520f;
        float radius = s * (.78f + progress * 2.45f);
        int alpha = (int) (235f * (1f - progress));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(3.5f, s * (.16f - progress * .075f)));
        p.setColor(withAlpha(gold, alpha));
        c.drawOval(x - radius * 1.55f, y + s * .56f - radius * .22f,
                x + radius * 1.55f, y + s * .56f + radius * .22f, p);
        p.setStrokeWidth(Math.max(1.5f, s * .035f));
        p.setColor(withAlpha(white, alpha / 2));
        c.drawOval(x - radius * 1.30f, y + s * .56f - radius * .12f,
                x + radius * 1.30f, y + s * .56f + radius * .12f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawRottweilerForearmMotion(Canvas c, Enemy e, float x, float y, float s, long now) {
        float windup = Math.max(0f, 1f - (e.nextBossFireAt - now) / 420f);
        float sinceFire = e.lastBossFireAt > 0L ? now - e.lastBossFireAt : 9999f;
        float slam = sinceFire >= 0f && sinceFire < 190f ? 1f - sinceFire / 190f : 0f;
        float sway = (float) Math.sin(now * .012f) * s * .025f;
        float pull = windup * s * .26f - slam * s * .45f;
        float drop = slam * s * .30f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(coral, 190));
        for (int side = -1; side <= 1; side += 2) {
            float dx = side * pull + sway;
            drawTriangle(c, x + side * 1.12f * s + dx, y - .10f * s + drop,
                    x + side * 1.55f * s + dx, y - .48f * s + drop,
                    x + side * .92f * s + dx, y + .10f * s + drop);
        }
    }

    private float bossChargeProgress(Enemy e, long now) {
        if (e.bossType != BOSS_DOBERMAN || !e.bossBeamCharging) return 0f;
        return Math.max(0f, Math.min(1f,
                (now - e.bossBeamChargeAt) / (float) BOSS_BEAM_CHARGE_MS));
    }

    // Converts shape points given relative to the boss centre (in units of s) into absolute coordinates.
    private float[] mechPts(float x, float y, float s, float... rel) {
        float[] out = new float[rel.length];
        for (int i = 0; i + 1 < rel.length; i += 2) {
            out[i] = x + rel[i] * s;
            out[i + 1] = y + rel[i + 1] * s;
        }
        return out;
    }

    private void fillMechPolyRel(Canvas c, float x, float y, float s, float... rel) {
        float[] pts = mechPts(x, y, s, rel);
        earPath.reset();
        earPath.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) earPath.lineTo(pts[i], pts[i + 1]);
        earPath.close();
        c.drawPath(earPath, p);
    }

    private void drawDobermanAura(Canvas c, float x, float y, float s, long now, boolean enraged) {
        // The soft green field separates the red armour from its surroundings.
        float auraPulse = .5f + .5f * (float) Math.sin(now * (enraged ? .034f : .014f));
        int auraGreen = Color.rgb(76, 132, 91);
        drawBossGlow(c, x, y, s * (1.48f + .24f * auraPulse), auraGreen,
                (enraged ? 66 : 48) + (int) (28 * auraPulse));
        drawBossGlow(c, x, y, s * (1.02f + .12f * auraPulse), Color.rgb(105, 166, 105),
                (enraged ? 34 : 25) + (int) (18 * auraPulse));
        // Preserve the original six red rotating rays exactly: same pulse, geometry, colour and spin.
        int col = enraged ? Color.rgb(255, 18, 62) : Color.rgb(255, 40, 110);
        float pulse = .5f + .5f * (float) Math.sin(now * (enraged ? .026f : .012f));
        p.setStyle(Paint.Style.FILL);
        float spin = now * (enraged ? .0026f : .0012f);
        for (int k = 0; k < 6; k++) {
            float ang = k * (float) (Math.PI / 3) + spin;
            float ca = (float) Math.cos(ang);
            float sa = (float) Math.sin(ang);
            float len = s * (1.50f + .30f * pulse);
            float bx = x + ca * s * 1.00f;
            float by = y + sa * s * 1.00f;
            float px = -sa * s * .10f;
            float py = ca * s * .10f;
            p.setColor(withAlpha(col, (enraged ? 190 : 140) - (int) (40 * pulse)));
            drawTriangle(c, bx + px, by + py, bx - px, by - py, x + ca * len, y + sa * len);
        }
        // Crimson electrical flecks sit on top of the muted green field; more erupt when enraged.
        int sparkCount = enraged ? 9 : 5;
        float sparkSpeed = enraged ? .0085f : .0055f;
        for (int i = 0; i < sparkCount; i++) {
            float phase = (now * sparkSpeed + i * (float) (Math.PI * 2.0 / sparkCount))
                    % (float) (Math.PI * 2.0);
            float radius = s * (1.38f + .10f * (float) Math.sin(now * .013f + i));
            float sx = x + (float) Math.cos(phase) * radius;
            float sy = y + (float) Math.sin(phase) * radius * .72f;
            p.setColor(withAlpha(Color.rgb(255, 55, 72), enraged ? 235 : 185));
            c.drawCircle(sx, sy, s * (enraged ? .035f : .026f), p);
            p.setColor(withAlpha(Color.rgb(255, 170, 150), enraged ? 205 : 145));
            c.drawCircle(sx, sy, s * .012f, p);
        }
    }

    private void drawDobermanBody(Canvas c, Enemy e, float x, float y, float s, long now,
                                  boolean flash, boolean enraged, float charge) {
        int hull = flash ? white : Color.rgb(38, 44, 64);
        int hullLight = flash ? white : Color.rgb(66, 75, 102);
        int hullDark = flash ? white : Color.rgb(20, 24, 36);
        int red = flash ? white : Color.rgb(150, 32, 40);
        int redDark = flash ? white : Color.rgb(96, 20, 28);
        int redEdge = flash ? white : Color.rgb(218, 74, 78);
        int visor = flash ? gold : Color.rgb(236, 26, 44);
        int visorCore = flash ? white : Color.rgb(255, 96, 96);
        int muzzle = flash ? white : Color.rgb(112, 98, 90);
        int muzzleLight = flash ? white : Color.rgb(156, 140, 128);
        float visorPulse = e.bossBeamCharging
                ? .72f + .28f * (float) Math.sin(now * (.035f + .055f * charge)) : .85f;

        p.setStyle(Paint.Style.FILL);

        // Side wings: large independent mechanical flex around the shoulder hinges.
        float wingBeat = (float) Math.sin(now * (enraged ? .026f : .018f));
        float wingAnticipation = charge * (float) Math.sin(now * .032f);
        for (int side = -1; side <= 1; side += 2) {
            float hingeX = x + side * 1.00f * s;
            float hingeY = y - .40f * s;
            float wingAngle = side * (wingBeat * (enraged ? 25f : 18f)
                    + wingAnticipation * 11f);
            c.save();
            c.rotate(wingAngle, hingeX, hingeY);
            p.setColor(red);
            fillMechPolyRel(c, x, y, s, side * 1.00f, -.40f, side * 1.94f, -.96f,
                    side * 1.90f, .02f, side * 1.30f, .30f, side * 1.00f, .22f);
            p.setColor(redDark);
            fillMechPolyRel(c, x, y, s, side * 1.06f, -.34f, side * 1.80f, -.84f,
                    side * 1.78f, -.02f, side * 1.30f, .22f, side * 1.06f, .16f);
            p.setColor(redEdge);
            fillMechPolyRel(c, x, y, s, side * 1.00f, -.40f, side * 1.94f, -.96f,
                    side * 1.92f, -.90f, side * 1.00f, -.34f);
            c.restore();
        }

        // Side pods with three firing ports each (six total)
        for (int side = -1; side <= 1; side += 2) {
            float left = side < 0 ? -1.30f : .98f;
            float outer = side < 0 ? left : left + .32f;
            float podHingeX = x + side * 1.14f * s;
            float podHingeY = y + .02f * s;
            float podAngle = side * (wingBeat * (enraged ? 12f : 8f) + wingAnticipation * 6f);
            c.save();
            c.rotate(podAngle, podHingeX, podHingeY);
            p.setColor(hull);
            c.drawRoundRect(x + left * s, y - .36f * s, x + (left + .32f) * s, y + .40f * s,
                    .08f * s, .08f * s, p);
            p.setColor(hullLight);
            c.drawRoundRect(x + (left + .06f) * s, y - .30f * s, x + (left + .26f) * s, y + .34f * s,
                    .05f * s, .05f * s, p);
            float[] portY = {-.18f, .04f, .26f};
            for (int i = 0; i < portY.length; i++) {
                float px = x + (left + .16f) * s;
                float py = y + portY[i] * s;
                p.setColor(hullDark);
                c.drawRect(side < 0 ? x + (outer - .14f) * s : x + outer * s, py - .04f * s,
                        side < 0 ? x + outer * s : x + (outer + .14f) * s, py + .04f * s, p);
                p.setColor(Color.rgb(255, 140, 30));
                c.drawCircle(px, py, .10f * s, p);
                p.setColor(hullDark);
                c.drawCircle(px, py, .065f * s, p);
                p.setColor(flash ? white : gold);
                c.drawCircle(px, py, .03f * s, p);
            }
            c.restore();
        }

        // Tall pointed fins from the crown
        for (int side = -1; side <= 1; side += 2) {
            p.setColor(hull);
            fillMechPolyRel(c, x, y, s, side * .62f, -.40f, side * .84f, -1.30f, side * .20f, -.46f);
            p.setColor(red);
            fillMechPolyRel(c, x, y, s, side * .60f, -.42f, side * .80f, -1.12f, side * .30f, -.48f);
        }

        // Head block
        p.setColor(hull);
        fillMechPolyRel(c, x, y, s, -.80f, -.45f, .80f, -.45f, .72f, .30f, .42f, .46f,
                -.42f, .46f, -.72f, .30f);
        p.setColor(hullLight);
        c.drawRoundRect(x - .30f * s, y - .66f * s, x + .30f * s, y - .42f * s, .05f * s, .05f * s, p);
        p.setColor(hullDark);
        c.drawRect(x - .22f * s, y - .60f * s, x - .06f * s, y - .56f * s, p);
        c.drawRect(x + .06f * s, y - .60f * s, x + .22f * s, y - .56f * s, p);
        c.drawOval(x - .88f * s, y - .35f * s, x - .64f * s, y + .25f * s, p);
        c.drawOval(x + .64f * s, y - .35f * s, x + .88f * s, y + .25f * s, p);

        // Aggressive red visor across the face, with gold core
        drawBossGlow(c, x, y - .06f * s, s * .62f, visor, (int) (80 + 90 * visorPulse));
        p.setColor(flash ? gold : visor);
        fillMechPolyRel(c, x, y, s, -.70f, -.24f, -.12f, -.08f, .12f, -.08f, .70f, -.24f,
                .58f, .00f, .12f, .04f, -.12f, .04f, -.58f, .00f);
        p.setColor(flash ? white : redDark);
        fillMechPolyRel(c, x, y, s, -.56f, -.20f, -.10f, -.07f, .10f, -.07f, .56f, -.20f,
                .46f, -.02f, .10f, .01f, -.10f, .01f, -.46f, -.02f);
        p.setColor(visorCore);
        c.drawRect(x - .40f * s, y - .13f * s, x + .40f * s, y - .11f * s, p);
        p.setColor(flash ? white : gold);
        c.drawCircle(x, y - .04f * s, .12f * s, p);
        p.setColor(white);
        c.drawCircle(x, y - .04f * s, .05f * s, p);

        // Metallic brown-grey muzzle
        p.setColor(muzzle);
        c.drawRoundRect(x - .42f * s, y + .10f * s, x + .42f * s, y + .42f * s, .08f * s, .08f * s, p);
        p.setColor(muzzleLight);
        c.drawRect(x - .30f * s, y + .17f * s, x + .30f * s, y + .20f * s, p);
        for (float tx = -.24f; tx <= .24f; tx += .16f) {
            fillMechPolyRel(c, x, y, s, tx - .05f, .40f, tx + .05f, .40f, tx, .52f);
        }

        // Two prominent white fangs
        p.setColor(white);
        fillMechPolyRel(c, x, y, s, -.36f, .38f, -.20f, .38f, -.28f, .82f);
        fillMechPolyRel(c, x, y, s, .20f, .38f, .36f, .38f, .28f, .82f);
    }

    private void drawDobermanDetails(Canvas c, Enemy e, float x, float y, float s, long now,
                                     float anticipation, boolean enraged) {
        // Three staggered burst cycles make the propulsion feel active and mechanical.
        // The faster enraged rhythm produces more frequent, harder thrust pulses.
        // Glowing orange and gold thrusters: one under each pod, one under the chin
        float[] thrX = {-1.14f, 1.14f, 0f};
        float[] thrY = {.40f, .40f, .50f};
        for (int i = 0; i < 3; i++) {
            float px = x + thrX[i] * s;
            float py = y + thrY[i] * s;
            float burstWave = (float) Math.sin(now * (enraged ? .0072f : .0052f) + i * 2.15f);
            float burst = Math.max(0f, burstWave);
            burst = burst * burst * burst;
            float thrust = .18f + .82f * burst;
            float len = s * ((i == 2 ? .34f : .48f) + (i == 2 ? .62f : .82f) * thrust);
            drawBossGlow(c, px, py + len * .5f, s * (.16f + .23f * thrust),
                    Color.rgb(255, 118, 36), 55 + (int) (190 * thrust));
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(Color.rgb(255, 138, 40), (int) (120 + 135 * thrust)));
            drawTriangle(c, px - s * (.07f + .05f * thrust), py, px + s * (.07f + .05f * thrust), py,
                    px, py + len);
            p.setColor(withAlpha(gold, (int) (130 + 125 * thrust)));
            drawTriangle(c, px - s * .05f, py, px + s * .05f, py, px, py + len * .78f);
            p.setColor(withAlpha(white, (int) (80 + 175 * thrust)));
            drawTriangle(c, px - s * .02f, py, px + s * .02f, py, px, py + len * .45f);
        }

        // Pulsing gold core in the visor
        float orb = .5f + .5f * (float) Math.sin(now * (enraged ? .055f : .018f));
        drawBossGlow(c, x, y - .04f * s, s * (enraged ? .34f + .18f * orb : .26f + .12f * orb),
                enraged ? Color.rgb(255, 92, 48) : gold,
                enraged ? 170 + (int) (85 * orb) : 120 + (int) (100 * orb));

        // Six ports light in a clear sequence before the next weapons volley.
        float[] portY = {-.18f, .04f, .26f};
        float sequencePosition = anticipation * 6f;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < portY.length; i++) {
                int sequenceIndex = side < 0 ? i : 5 - i;
                float sequential = Math.max(0f, 1f - Math.abs(sequencePosition - sequenceIndex) / 1.15f);
                float glowPort = Math.max(anticipation * .72f, sequential) * .82f + orb * .18f;
                drawBossGlow(c, x + side * 1.14f * s, y + portY[i] * s, s * (.18f + .08f * glowPort),
                        Color.rgb(255, 140, 30), (int) (35 + 190 * glowPort));
            }
        }

        // Enraged: red sparks shed from the fin tips
        if (enraged) {
            p.setStyle(Paint.Style.FILL);
            for (int side = -1; side <= 1; side += 2) {
                for (int k = 0; k < 5; k++) {
                    float ph = (now * .0046f + k * .20f) % 1f;
                    p.setColor(withAlpha(Color.rgb(255, 70, 90), (int) (235f * (1f - ph))));
                    c.drawCircle(x + side * (.84f + .14f * ph) * s, y + (-1.30f - .38f * ph) * s,
                            s * (.035f + .025f * (1f - ph)), p);
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawDobermanChargeFx(Canvas c, float x, float y, float s, long now, float charge) {
        if (charge <= 0f) return;
        float pulse = .82f + .18f * (float) Math.sin(now * (.035f + charge * .045f));
        float plumeLength = s * (.30f + .95f * charge);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(5f, s * (.075f + .045f * charge)));
        p.setColor(withAlpha(coral, (int) (190f * charge * pulse)));
        c.drawLine(x - s * 1.30f, y + s * .12f, x - s * (1.48f + .20f * charge), y + s * .35f, p);
        c.drawLine(x + s * 1.30f, y + s * .12f, x + s * (1.48f + .20f * charge), y + s * .35f, p);
        p.setStyle(Paint.Style.FILL);
        for (int side = -1; side <= 1; side += 2) {
            float podX = x + side * s * (1.55f + .24f * charge);
            float podY = y + s * .38f;
            drawBossGlow(c, podX, podY + plumeLength * .32f,
                    s * (.32f + .45f * charge), coral, (int) (155f * charge * pulse));
            p.setColor(withAlpha(coral, (int) (225f * charge * pulse)));
            drawTriangle(c, podX - s * .13f, podY, podX + s * .13f, podY,
                    podX, podY + plumeLength);
            p.setColor(withAlpha(white, (int) (220f * charge * pulse)));
            drawTriangle(c, podX - s * .045f, podY, podX + s * .045f, podY,
                    podX, podY + plumeLength * .62f);
        }
        drawBossGlow(c, x, y - s * .12f, s * (.42f + .42f * charge),
                Color.rgb(255, 35, 75), (int) (145f * charge * pulse));
    }

    private void drawBulldogCannonFlash(Canvas c, Enemy e, float x, float y, float s, long now) {
        if (e.lastBossFireAt <= 0L) return;
        long age = now - e.lastBossFireAt;
        if (age < 0L || age > 150L) return;
        float k = 1f - age / 150f;
        for (int side = -1; side <= 1; side += 2) {
            long sideAge = age + (side > 0 ? -55L : 0L);
            if (sideAge < 0L || sideAge > 105L) continue;
            float sidePower = 1f - sideAge / 105f;
            float mx = x + side * s * 1.60f;
            float my = y - s * .02f;
            drawBossGlow(c, mx, my, s * (.30f + .30f * sidePower), gold,
                    (int) (220f * sidePower));
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(white, (int) (245f * sidePower)));
            c.drawCircle(mx, my, s * (.075f + .09f * sidePower), p);
            p.setColor(withAlpha(gold, (int) (220f * sidePower)));
            drawTriangle(c, mx - s * .10f, my, mx + s * .10f, my,
                    mx, my + s * (.30f + .24f * sidePower));
        }
    }

    private void drawBossAfterimages(Canvas c, Enemy e, int w, int h, long now, float s) {
        int type = e.bossType;
        if (type < 0 || type > 2) return;
        if (now - bossGhostLastSample[type] >= 55L) {
            bossGhostLastSample[type] = now;
            bossGhostHead[type] = (bossGhostHead[type] + 1) % 3;
            int slot = bossGhostHead[type];
            bossGhostX[type][slot] = e.x;
            bossGhostY[type][slot] = e.y;
            bossGhostAt[type][slot] = now;
        }
        int colour = type == BOSS_BULLDOG ? Color.rgb(80, 225, 255)
                : type == BOSS_DOBERMAN ? Color.rgb(255, 65, 145)
                : Color.rgb(255, 190, 65);
        float currentX = e.x * w, currentY = e.y * h;
        for (int i = 0; i < 3; i++) {
            int slot = (bossGhostHead[type] - i + 3) % 3;
            long sampled = bossGhostAt[type][slot];
            if (sampled <= 0L || now - sampled > 230L) continue;
            float gx = bossGhostX[type][slot] * w;
            float gy = bossGhostY[type][slot] * h;
            if (Math.abs(gx - currentX) + Math.abs(gy - currentY) < s * .05f) continue;
            int alpha = (int) (82f * (1f - (now - sampled) / 230f));
            if (alpha <= 0) continue;
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(colour, alpha));
            c.drawOval(gx - s * .72f, gy - s * .66f, gx + s * .72f, gy + s * .72f, p);
            if (type == BOSS_ROTTWEILER) {
                drawTriangle(c, gx - s * .48f, gy - s * .30f, gx - s * .95f, gy - s * .70f, gx - s * .58f, gy + s * .08f);
                drawTriangle(c, gx + s * .48f, gy - s * .30f, gx + s * .95f, gy - s * .70f, gx + s * .58f, gy + s * .08f);
            } else if (type == BOSS_BULLDOG) {
                c.drawRoundRect(gx - s * 1.05f, gy - s * .18f, gx + s * 1.05f, gy + s * .42f, s * .12f, s * .12f, p);
            } else {
                drawTriangle(c, gx - s * .45f, gy - s * .35f, gx - s * .68f, gy - s * 1.02f, gx - s * .18f, gy - s * .55f);
                drawTriangle(c, gx + s * .45f, gy - s * .35f, gx + s * .68f, gy - s * 1.02f, gx + s * .18f, gy - s * .55f);
                c.drawRect(gx - s * 1.15f, gy - s * .05f, gx - s * .78f, gy + s * .30f, p);
                c.drawRect(gx + s * .78f, gy - s * .05f, gx + s * 1.15f, gy + s * .30f, p);
            }
        }
    }

    private void spawnBossSparks(float nx, float ny, int count, long now, int colour) {
        for (int i = 0; i < count; i++) {
            int slot = bossSparkCursor;
            bossSparkCursor = (bossSparkCursor + 1) % BOSS_SPARK_POOL;
            double angle = random.nextDouble() * Math.PI * 2.0;
            float speed = .00030f + random.nextFloat() * .00072f;
            bossSparkX[slot] = nx;
            bossSparkY[slot] = ny;
            bossSparkVX[slot] = (float) Math.cos(angle) * speed;
            bossSparkVY[slot] = (float) Math.sin(angle) * speed;
            bossSparkStart[slot] = now;
            bossSparkLife[slot] = 300 + random.nextInt(61);
            bossSparkColour[slot] = colour;
        }
    }

    private void spawnBossDeathSparks(Enemy e, long now) {
        if (!e.isBoss) return;
        spawnBossSparks(e.x, e.y, 42, now, gold);
        spawnBossSparks(e.x, e.y, 28, now, coral);
    }

    private void drawBossSparks(Canvas c, int w, int h, long now) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < BOSS_SPARK_POOL; i++) {
            int life = bossSparkLife[i];
            if (life <= 0) continue;
            long age = now - bossSparkStart[i];
            if (age < 0L || age >= life) { bossSparkLife[i] = 0; continue; }
            float t = age / (float) life;
            float px = (bossSparkX[i] + bossSparkVX[i] * age) * w;
            float py = (bossSparkY[i] + bossSparkVY[i] * age + .00000035f * age * age) * h;
            float radius = Math.max(1.4f, h * .0065f * (1f - t));
            p.setColor(withAlpha(bossSparkColour[i], (int) (255f * (1f - t))));
            c.drawCircle(px, py, radius, p);
            if (t < .55f) {
                p.setColor(withAlpha(white, (int) (150f * (1f - t / .55f))));
                c.drawCircle(px, py, radius * .38f, p);
            }
        }
    }

    private void onBossBeamImpact(long now) {
        triggerShake(now, 1.1f);
        hitStopUntil = now + HIT_STOP_MS;
        addBlast(playerX, playerY, white, true, now);
        spawnBossSparks(playerX, playerY, 28, now, coral);
        spawnBossSparks(playerX, playerY, 14, now, white);
    }

    private void drawBeamStarburst(Canvas c, float x, float y, float radius, long now) {
        float pulse = .82f + .18f * (float) Math.sin(now * .045f);
        Paint.Cap oldCap = p.getStrokeCap();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(2f, radius * .10f));
        p.setColor(withAlpha(gold, 230));
        for (int ray = 0; ray < 12; ray++) {
            double a = ray * Math.PI / 6.0;
            float inner = radius * .42f;
            float outer = radius * (ray % 2 == 0 ? 1.18f : .88f) * pulse;
            c.drawLine(x + (float) Math.cos(a) * inner, y + (float) Math.sin(a) * inner,
                    x + (float) Math.cos(a) * outer, y + (float) Math.sin(a) * outer, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(white, 230));
        c.drawCircle(x, y, radius * .28f * pulse, p);
        p.setStrokeCap(oldCap);
    }

    private void drawInvincibleAura(Canvas c, float x, float y, float minSide, long now) {
        float pulse = .5f + .5f * (float) Math.sin(now * .012f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, minSide * .004f));
        p.setColor(withAlpha(mint, 145 + (int) (70 * pulse)));
        c.drawCircle(x, y, minSide * (.045f + .004f * pulse), p);
        p.setStrokeWidth(Math.max(1.2f, minSide * .002f));
        p.setColor(withAlpha(gold, 110 + (int) (45 * pulse)));
        c.drawCircle(x, y, minSide * (.053f + .003f * pulse), p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawBossDeathBeams(Canvas c, int w, int h, long now) {
        for (Enemy e : enemies) {
            if (!e.isBoss || e.bossType != BOSS_DOBERMAN) continue;
            if (!e.bossBeamCharging && now >= e.bossBeamUntil) continue;
            float x = e.bossBeamX * w;
            float bossSize = Math.min(w, h) * .132f;
            float top = (e.y - bossSize / h * .15f) * h;
            float bottom = Math.min(h * .94f, playerY * h + h * .035f);
            p.setStyle(Paint.Style.STROKE);
            if (e.bossBeamCharging) {
                float pulse = .65f + .35f * (float) Math.sin(now * .035f);
                // Keep the original seven-particle orbit, but restore a stronger visible gold charge.
                for (int i = 0; i < 7; i++) {
                    float phase = (now * .004f + i * 0.897f);
                    float radius = h * (.018f + .020f * (1f - pulse));
                    float px = x + (float) Math.cos(phase) * radius;
                    float py = top + (float) Math.sin(phase) * radius * .55f;
                    float particleSize = Math.max(2.4f, h * .0040f);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(withAlpha(gold, (int) (235 * pulse)));
                    c.drawCircle(px, py, particleSize, p);
                    p.setColor(withAlpha(white, (int) (190 * pulse)));
                    c.drawCircle(px, py, particleSize * .38f, p);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setColor(withAlpha(coral, (int) (105 * pulse)));
                p.setStrokeWidth(Math.max(9f, h * .020f));
                c.drawLine(x, top, x, bottom, p);
                p.setColor(withAlpha(Color.rgb(255, 45, 55), (int) (220 * pulse)));
                p.setStrokeWidth(Math.max(4f, h * .008f));
                c.drawLine(x, top, x, bottom, p);
                p.setColor(withAlpha(gold, (int) (185 * pulse)));
                p.setStrokeWidth(Math.max(2.5f, h * .0045f));
                c.drawLine(x, top, x, bottom, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f, h * .004f));
                c.drawCircle(x, bottom, h * (.018f + .004f * pulse), p);
                p.setStyle(Paint.Style.FILL);
            } else {
                long beamStart = e.bossBeamUntil - BOSS_BEAM_DURATION_MS;
                long beamAge = now - beamStart;
                if (beamAge >= 0L && beamAge < 145L) {
                    float flashPower = 1f - beamAge / 145f;
                    drawBossGlow(c, x, top, h * (.055f + .035f * flashPower), white,
                            (int) (220f * flashPower));
                    drawBeamStarburst(c, x, top, h * (.032f + .020f * flashPower), now);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setColor(withAlpha(Color.rgb(255, 20, 35), 105));
                p.setStrokeWidth(Math.max(25f, h * .052f));
                c.drawLine(x, top, x, bottom, p);
                p.setColor(withAlpha(coral, 225));
                p.setStrokeWidth(Math.max(12f, h * .025f));
                c.drawLine(x, top, x, bottom, p);
                p.setColor(withAlpha(gold, 235));
                p.setStrokeWidth(Math.max(6f, h * .012f));
                c.drawLine(x, top, x, bottom, p);
                p.setColor(withAlpha(white, 245));
                p.setStrokeWidth(Math.max(3f, h * .006f));
                c.drawLine(x, top, x, bottom, p);
                drawBossGlow(c, x, bottom, h * .075f, coral, 175);
                float travel = ((now - e.bossBeamUntil + BOSS_BEAM_DURATION_MS) % 720L) / 720f;
                p.setStyle(Paint.Style.STROKE);
                for (int ring = 0; ring < 3; ring++) {
                    float progress = (travel + ring / 3f) % 1f;
                    float ry = top + (bottom - top) * progress;
                    float radius = h * (.012f + .006f * (1f - progress));
                    p.setStrokeWidth(Math.max(2f, h * .004f));
                    p.setColor(withAlpha(ring == 1 ? white : gold, 210));
                    c.drawOval(x - radius * .72f, ry - radius, x + radius * .72f, ry + radius, p);
                }
                drawBeamStarburst(c, x, bottom, h * .042f, now);
            }
            p.setStyle(Paint.Style.FILL);
            // Gold emitter collar anchors the beam at the Doberman's weapon.
            drawBossGlow(c, x, top, h * .040f, gold, e.bossBeamCharging ? 95 : 185);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, h * .009f));
            p.setColor(withAlpha(gold, e.bossBeamCharging ? 165 : 235));
            c.drawOval(x - h * .027f, top - h * .012f, x + h * .027f, top + h * .012f, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    // ---- Armored Mech-Bulldog drawing ----
    private void fillMechPoly(Canvas c, float... pts) {
        earPath.reset();
        earPath.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) earPath.lineTo(pts[i], pts[i + 1]);
        earPath.close();
        c.drawPath(earPath, p);
    }

    private static float mechClamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    // Barrels slam back toward the shoulders on each volley, then ease home.
    private static float mechRecoilKick(float sinceFire, float s) {
        if (sinceFire < 0f || sinceFire > 285f) return 0f;
        float k = 1f - sinceFire / 285f;
        return s * .38f * k * k;
    }

    // 1 at the instant the jaw snaps shut after a volley, fading to 0.
    private static float mechBite(float sinceFire) {
        if (sinceFire < 0f || sinceFire >= 330f) return 0f;
        float t = 1f - sinceFire / 330f;
        return t * t * (3f - 2f * t);
    }

    private void drawMechBulldogBody(Canvas c, Enemy e, float x, float y, float s, long now,
                                     boolean flash, boolean enraged, float anticipation) {
        int steel = flash ? white : Color.rgb(57, 66, 86);
        int steelDark = flash ? white : Color.rgb(28, 33, 46);
        int steelLight = flash ? white : Color.rgb(96, 108, 130);
        int iron = flash ? white : Color.rgb(92, 66, 54);
        int ivory = flash ? white : Color.rgb(238, 230, 208);
        int eyeColour = flash ? gold : (enraged ? Color.rgb(255, 24, 36) : Color.rgb(255, 42, 42));
        float fire = e.lastBossFireAt > 0L ? now - e.lastBossFireAt : 9999f;
        float kick = mechRecoilKick(fire, s);
        float bite = mechBite(fire);
        float growl = .5f + .5f * (float) Math.sin(now * (enraged ? .025f : .016f));
        float jaw = mechClamp(.20f + .22f * growl + .92f * anticipation) * (1f - bite);
        float jawTop = y + .22f * s + jaw * .48f * s;
        float jawBottom = jawTop + (.24f + .08f * jaw) * s;
        float jowlDrop = jaw * .20f * s;
        float hydraulic = (float) Math.sin(now * .012f) * .03f * s;

        // ---- chassis ----
        p.setStyle(Paint.Style.FILL);
        p.setColor(steel);
        fillMechPoly(c, x - .92f * s, y - .20f * s, x + .92f * s, y - .20f * s,
                x + .78f * s, y + .48f * s, x - .78f * s, y + .48f * s);
        p.setColor(steelLight);
        fillMechPoly(c, x - .40f * s, y - .10f * s, x + .40f * s, y - .10f * s,
                x + .28f * s, y + .34f * s, x, y + .42f * s, x - .28f * s, y + .34f * s);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(2f, s * .035f));
        p.setColor(steelDark);
        for (int i = 0; i < 3; i++) {
            float vy = y + .02f * s + i * .10f * s;
            c.drawLine(x - .70f * s, vy, x - .50f * s, vy, p);
            c.drawLine(x + .50f * s, vy, x + .70f * s, vy, p);
        }
        p.setStyle(Paint.Style.FILL);

        // ---- shoulders: pauldron, hydraulic ram, twin cannon barrels ----
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.translate(side * kick * .34f, kick * .20f);
            float mx0 = x + side * .90f * s;
            float my0 = y - .16f * s;
            float theta = side > 0 ? 12.8f : 167.2f;
            float cs = (float) Math.cos(Math.toRadians(theta));
            float sn = (float) Math.sin(Math.toRadians(theta));

            p.setColor(steelDark);
            c.drawOval(mx0 - .34f * s, my0 - .26f * s, mx0 + .34f * s, my0 + .26f * s, p);
            p.setColor(steel);
            c.drawOval(mx0 - .28f * s, my0 - .21f * s, mx0 + .28f * s, my0 + .21f * s, p);
            p.setColor(steelLight);
            c.drawCircle(mx0, my0 - .14f * s, s * .025f, p);

            // Hydraulic ram: chrome rod runs from the torso to the cannon underside.
            // On recoil the rod slides back into its housing.
            float bodyX = x + side * .62f * s;
            float bodyY = y + .10f * s;
            float lx = .30f * s - kick * .8f + hydraulic;
            float ly = .14f * s;
            float rodX = mx0 + lx * cs - ly * sn;
            float rodY = my0 + lx * sn + ly * cs;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, s * .05f));
            p.setColor(steelLight);
            c.drawLine(bodyX, bodyY, rodX, rodY, p);
            p.setStrokeWidth(Math.max(5f, s * .12f));
            p.setColor(steelDark);
            c.drawLine(bodyX, bodyY, bodyX + (rodX - bodyX) * .42f, bodyY + (rodY - bodyY) * .42f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(steelLight);
            c.drawCircle(bodyX, bodyY, s * .07f, p);

            // Twin barrels, drawn in the cannon's own frame so they recoil along their axis.
            c.save();
            c.translate(mx0, my0);
            c.rotate(theta);
            for (int bi = -1; bi <= 1; bi += 2) {
                float off = bi * .095f * s;
                p.setColor(steelDark);
                c.drawRect(.04f * s - kick, off - .06f * s, .74f * s - kick, off + .06f * s, p);
                p.setColor(steelLight);
                c.drawRect(.04f * s - kick, off - .06f * s, .74f * s - kick, off - .042f * s, p);
                c.drawRect(.60f * s - kick, off - .075f * s, .74f * s - kick, off + .075f * s, p);
                p.setColor(flash ? gold : Color.rgb(10, 12, 18));
                c.drawCircle(.74f * s - kick, off, .035f * s, p);
            }
            c.restore();
            c.restore();
        }

        // ---- swept-back armour ears ----
        p.setColor(steelDark);
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .66f * s, y - .62f * s,
                    x + side * 1.16f * s, y - .94f * s,
                    x + side * 1.08f * s, y - .26f * s,
                    x + side * .72f * s, y - .20f * s);
        }

        // ---- crest spikes ----
        p.setColor(steelLight);
        for (int i = -2; i <= 2; i++) {
            float sx = x + i * .20f * s;
            float tip = y - (1.10f - .05f * Math.abs(i)) * s;
            fillMechPoly(c, sx - .09f * s, y - .68f * s, sx + .09f * s, y - .68f * s, sx, tip);
        }

        // ---- skull ----
        p.setColor(iron);
        c.drawOval(x - .80f * s, y - .92f * s, x + .80f * s, y + .22f * s, p);

        // ---- articulated jowls: two plates per side, dropping as the jaw opens ----
        for (int side = -1; side <= 1; side += 2) {
            p.setColor(steelDark);
            fillMechPoly(c, x + side * .50f * s, y + .02f * s,
                    x + side * .88f * s, y + .12f * s,
                    x + side * .92f * s, y + .44f * s + jowlDrop,
                    x + side * .66f * s, y + .58f * s + jowlDrop,
                    x + side * .50f * s, y + .36f * s);
            p.setColor(steel);
            fillMechPoly(c, x + side * .66f * s, y + .58f * s + jowlDrop,
                    x + side * .92f * s, y + .44f * s + jowlDrop,
                    x + side * .82f * s, y + .70f * s + jowlDrop,
                    x + side * .60f * s, y + .72f * s + jowlDrop);
        }

        // ---- angled brow plates ----
        p.setColor(steelDark);
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .80f * s, y - .58f * s,
                    x + side * .08f * s, y - .32f * s,
                    x + side * .08f * s, y - .22f * s,
                    x + side * .78f * s, y - .44f * s);
        }

        // ---- glowing angry eyes ----
        float eyeGlow = .5f + .5f * (float) Math.sin(now * (enraged ? .025f : .010f));
        for (int side = -1; side <= 1; side += 2) {
            float ex = x + side * .38f * s;
            float ey = y - .15f * s;
            drawBossGlow(c, ex, ey, s * .34f, eyeColour, 110 + (int) (80 * eyeGlow));
            p.setStyle(Paint.Style.FILL);
            p.setColor(eyeColour);
            c.drawOval(ex - .17f * s, ey - .065f * s, ex + .17f * s, ey + .065f * s, p);
            p.setColor(white);
            c.drawOval(ex - .07f * s, ey - .02f * s, ex + .07f * s, ey + .02f * s, p);
        }

        // ---- snout and nose ----
        p.setColor(iron);
        c.drawOval(x - .52f * s, y - .14f * s, x + .52f * s, y + .22f * s, p);
        p.setColor(flash ? white : Color.rgb(14, 10, 14));
        c.drawRoundRect(x - .22f * s, y - .08f * s, x + .22f * s, y + .03f * s, .05f * s, .05f * s, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, s * .03f));
        p.setColor(steelDark);
        c.drawLine(x - .34f * s, y - .08f * s, x - .12f * s, y - .02f * s, p);
        c.drawLine(x + .34f * s, y - .08f * s, x + .12f * s, y - .02f * s, p);
        p.setStyle(Paint.Style.FILL);

        // ---- mouth: cavity, lower teeth, lower jaw, upper teeth ----
        p.setColor(flash ? white : Color.rgb(26, 6, 12));
        c.drawOval(x - .40f * s, y + .16f * s, x + .40f * s, jawTop + .04f * s, p);
        p.setColor(ivory);
        for (int i = -2; i <= 2; i++) {
            float tx = x + i * .12f * s + .06f * s;
            fillMechPoly(c, tx - .04f * s, jawTop + .02f * s, tx + .04f * s, jawTop + .02f * s,
                    tx, jawTop - .10f * s);
        }
        p.setColor(steel);
        fillMechPoly(c, x - .44f * s, jawTop, x + .44f * s, jawTop,
                x + .36f * s, jawBottom, x - .36f * s, jawBottom);
        p.setColor(ivory);
        for (int i = -2; i <= 2; i++) {
            float tx = x + i * .12f * s;
            fillMechPoly(c, tx - .045f * s, y + .18f * s, tx + .045f * s, y + .18f * s,
                    tx, y + .30f * s);
        }

        // ---- prominent tusks rising from the jaw corners ----
        p.setColor(ivory);
        for (int side = -1; side <= 1; side += 2) {
            fillMechPoly(c, x + side * .40f * s, jawTop + .04f * s,
                    x + side * .27f * s, jawTop + .02f * s,
                    x + side * .60f * s, y - .14f * s + jaw * .04f * s);
        }
    }

    private void drawMechBulldogDetails(Canvas c, Enemy e, float x, float y, float s, long now,
                                        float anticipation, boolean enraged) {
        float fire = e.lastBossFireAt > 0L ? now - e.lastBossFireAt : 9999f;

        // Furnace core in the chest; pulses faster when enraged.
        float core = .5f + .5f * (float) Math.sin(now * (enraged ? .046f : .020f));
        float corePulse = enraged ? 1.18f + .28f * core : 1f + .12f * core;
        drawBossGlow(c, x, y + .30f * s, s * (.30f + .17f * core) * corePulse,
                Color.rgb(255, 120, 40), 135 + (int) (115 * core));
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(gold, 200 + (int) (55 * core)));
        c.drawCircle(x, y + .30f * s, s * .085f, p);

        // Muzzle charge glow while the cannons wind up.
        if (anticipation > .15f) {
            for (int side = -1; side <= 1; side += 2) {
                drawBossGlow(c, x + side * 1.60f * s, y - .02f * s,
                        s * (.18f + .26f * anticipation), gold, (int) (200f * anticipation));
            }
        }

        // Steam vents from each barrel after a volley.
        p.setStyle(Paint.Style.FILL);
        for (int side = -1; side <= 1; side += 2) {
            for (int puff = 0; puff < 3; puff++) {
                float age = fire - puff * 75f;
                if (age < 0f || age > 650f) continue;
                float t = age / 650f;
                float px = x + side * (1.46f + .18f * t) * s;
                float py = y - .04f * s - t * .45f * s;
                p.setColor(withAlpha(Color.rgb(228, 236, 246), (int) (175f * (1f - t))));
                c.drawCircle(px, py, s * (.09f + .20f * t), p);
            }
        }

        // Shockwave ring from the jaw when it snaps shut.
        if (fire >= 0f && fire < 430f) {
            float t = fire / 430f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, s * .09f * (1f - t)));
            p.setColor(withAlpha(gold, (int) (235f * (1f - t))));
            c.drawCircle(x, y + .38f * s, s * (.92f + 1.75f * t), p);
            p.setStyle(Paint.Style.FILL);
        }

        // Hydraulic sparks at the shoulder joints while the rams slam.
        float slam = (float) Math.sin(now * .021f);
        if (slam > .90f || fire < 160f) {
            p.setStyle(Paint.Style.FILL);
            for (int side = -1; side <= 1; side += 2) {
                for (int k = 0; k < 3; k++) {
                    float ang = now * .03f + k * 2.1f + side;
                    float dist = s * (.12f + .10f * (float) Math.sin(now * .05f + k));
                    float sx = x + side * .66f * s + (float) Math.cos(ang) * dist;
                    float sy = y + .10f * s + (float) Math.sin(ang) * dist;
                    p.setColor(withAlpha(k == 0 ? white : gold, 230));
                    c.drawCircle(sx, sy, Math.max(1.5f, s * .022f), p);
                }
            }
        }

        // Smoke curls off the crest when enraged.
        if (enraged) {
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 3; i++) {
                float ph = (now * .00045f + i / 3f) % 1f;
                float px = x + (i - 1) * .45f * s + (float) Math.sin(ph * 6.28f + i) * .05f * s;
                float py = y - .98f * s - ph * .70f * s;
                p.setColor(withAlpha(Color.rgb(120, 120, 132), (int) (120f * (1f - ph))));
                c.drawCircle(px, py, s * (.07f + .14f * ph), p);
            }
        }

        // Violent electrical arcs crawl around the reactor when the Bulldog is enraged.
        if (enraged) {
            float arcPulse = .55f + .45f * (float) Math.sin(now * .055f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(3f, s * .045f));
            p.setColor(withAlpha(Color.rgb(80, 225, 255), (int) (150f + 105f * arcPulse)));
            for (int side = -1; side <= 1; side += 2) {
                float ax = x + side * .48f * s;
                float ay = y + .30f * s;
                float kick = (float) Math.sin(now * .038f + side) * .10f * s;
                c.drawLine(ax, ay, ax + side * .18f * s, ay - .12f * s + kick, p);
                c.drawLine(ax + side * .18f * s, ay - .12f * s + kick,
                        ax + side * .30f * s, ay + .02f * s - kick, p);
                c.drawLine(ax + side * .30f * s, ay + .02f * s - kick,
                        ax + side * .48f * s, ay - .18f * s, p);
            }
            p.setStyle(Paint.Style.FILL);
            drawBossGlow(c, x, y + .30f * s, s * .52f, Color.rgb(80, 225, 255),
                    (int) (55f + 75f * arcPulse));
        }

        // Cyan visor scanner sweeping across the face.
        float scanX = x - s * .58f + ((now * .0018f) % 1f) * s * 1.16f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, s * .035f));
        p.setColor(withAlpha(Color.rgb(80, 225, 255), 200));
        c.drawLine(scanX, y - .40f * s, scanX + .12f * s, y - .40f * s, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawAlphaHoundBoss(Canvas c, Enemy e, int w, int h, long now) {
        float charge = bossChargeProgress(e, now);
        float x = e.x * w + charge * charge * Math.min(w, h) * .010f
                * (float) Math.sin(now * .23f);
        float y = e.y * h;
        float s = Math.min(w, h) * 0.132f;
        boolean flash = now < e.flashUntil;
        float healthFraction = e.hp / (float) Math.max(1, e.maxHp);
        boolean enraged = healthFraction < .35f;
        float breath = 1f + (enraged ? .055f : .025f) * (float) Math.sin(now * (enraged ? .020f : .010f));
        float hover = (float) Math.sin(now * (enraged ? .009f : .0045f) + e.bossType) * s * (enraged ? .055f : .025f);
        float bank = (float) Math.sin(now * (enraged ? .008f : .0035f) + e.bossType * 1.7f) * (enraged ? 8f : 4f);
        float anticipation = Math.max(0f, 1f - (e.nextBossFireAt - now) / 420f);
        float recoil = e.lastBossFireAt > 0L
                ? Math.max(0f, 1f - (now - e.lastBossFireAt) / 190f) * s * .14f
                : anticipation * (float) Math.sin(anticipation * Math.PI) * s * .075f;
        float entryScale = bossEntryAt > 0L && now - bossEntryAt < BOSS_ENTRY_MS
                ? .62f + .38f * Math.min(1f, (now - bossEntryAt) / (float) BOSS_ENTRY_MS) : 1f;
        float teleportScale = 1f;
        if (e.bossTeleportPhase == 1) {
            teleportScale = Math.max(.08f, 1f - (now - e.bossTeleportPhaseAt) / 150f);
        } else if (e.bossTeleportPhase == 2) {
            teleportScale = Math.min(1f, .08f + (now - e.bossTeleportPhaseAt) / 220f);
        }
        float rottweilerSlamLift = 0f;
        if (e.bossType == BOSS_ROTTWEILER && e.rottweilerSlamStartAt > 0L) {
            float slamAge = (float) ((now - e.rottweilerSlamStartAt) % ROTTWEILER_SLAM_CYCLE_MS);
            if (slamAge >= 0f && slamAge < ROTTWEILER_SLAM_IMPACT_AT) {
                rottweilerSlamLift = .34f * s * smoothStep(slamAge / 1050f);
            } else if (slamAge >= ROTTWEILER_SLAM_IMPACT_AT
                    && slamAge < ROTTWEILER_SLAM_IMPACT_AT + 195f) {
                float impact = (float) Math.sin(Math.PI * (slamAge - ROTTWEILER_SLAM_IMPACT_AT) / 195f);
                rottweilerSlamLift = -.12f * s * impact;
            } else if (slamAge >= ROTTWEILER_SLAM_IMPACT_AT + 195f
                    && slamAge < ROTTWEILER_SLAM_IMPACT_AT + 560f) {
                float settle = (slamAge - ROTTWEILER_SLAM_IMPACT_AT - 195f) / 365f;
                rottweilerSlamLift = .025f * s * (1f - settle) * (float) Math.sin(settle * Math.PI * 3f);
            }
        }
        drawBossAfterimages(c, e, w, h, now, s);
        c.save();
        c.translate(x, y + hover - rottweilerSlamLift);
        c.scale(entryScale * teleportScale, entryScale * teleportScale);
        c.rotate(bank);
        c.scale(1f + (enraged ? .025f : .012f) * (float) Math.sin(now * .014f), breath);
        c.translate(-x, -y);
        if (recoil > 0f) c.translate(0f, recoil);

        int haloColour = e.bossType == BOSS_BULLDOG ? Color.rgb(80, 225, 255)
                : e.bossType == BOSS_DOBERMAN ? Color.rgb(255, 55, 145)
                : Color.rgb(255, 190, 65);

        int auraColour = e.bossType == BOSS_DOBERMAN ? Color.rgb(76, 132, 91)
                : (enraged ? Color.rgb(255, 48, 72) : haloColour);
        if (e.bossType == BOSS_DOBERMAN) {
            drawBossGlow(c, x, y, s * 1.72f, auraColour, enraged ? 38 : 28);
            drawBossGlow(c, x, y, s * 1.16f, auraColour, enraged ? 24 : 18);
        } else {
            drawBossGlow(c, x, y, s * 1.85f, auraColour, enraged ? 135 : 95);
            drawBossGlow(c, x, y, s * 1.20f, auraColour, enraged ? 120 : 80);
        }
        if (e.bossType == BOSS_ROTTWEILER) drawRottweilerAura(c, x, y, s, now, enraged);
        if (e.bossType == BOSS_DOBERMAN) drawDobermanAura(c, x, y, s, now, enraged);

        if (e.bossShieldHp > 0) {
            if (e.bossType == BOSS_BULLDOG) {
                int cyan = Color.rgb(70, 225, 255);
                float pulse = .5f + .5f * (float) Math.sin(now * .009f);
                drawBossGlow(c, x, y, s * 1.65f, cyan, 62 + (int) (30 * pulse));
                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(cyan, 24 + (int) (15 * pulse)));
                c.drawOval(x - s * 1.48f, y - s * 1.20f, x + s * 1.48f, y + s * 1.18f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(3f, s * .105f));
                p.setColor(withAlpha(cyan, 165 + (int) (70 * pulse)));
                c.drawOval(x - s * 1.48f, y - s * 1.20f, x + s * 1.48f, y + s * 1.18f, p);
                p.setStrokeWidth(Math.max(1.5f, s * .035f));
                p.setColor(withAlpha(white, 90 + (int) (55 * pulse)));
                c.drawArc(x - s * 1.30f, y - s * 1.06f, x + s * 1.30f, y + s * 1.05f,
                        205f, 130f, false, p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(3f, s * 0.13f));
                p.setColor(withAlpha(Color.rgb(85, 255, 145), 175 + (int) (55 * Math.sin(now * 0.012f))));
                c.drawCircle(x, y, s * 1.48f, p);
            }
            p.setStyle(Paint.Style.FILL);
        }

        if (e.bossShieldHp > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2.2f, s * 0.08f));
            p.setColor(withAlpha(haloColour, 125 + (int) (55 * Math.sin(now * 0.008f))));
            c.drawCircle(x, y, s * 1.62f, p);
            p.setStrokeWidth(Math.max(1.2f, s * 0.04f));
            p.setColor(withAlpha(haloColour, 75));
            c.drawCircle(x, y, s * 1.78f, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setStyle(Paint.Style.FILL);

        if (e.bossType == BOSS_BULLDOG) {
            drawMechBulldogBody(c, e, x, y, s, now, flash, enraged, anticipation);
        } else if (e.bossType == BOSS_DOBERMAN) {
            drawDobermanBody(c, e, x, y, s, now, flash, enraged, charge);
        } else {
            drawRottweilerBody(c, e, x, y, s, now, flash, enraged, anticipation);
        }

        // Animated signature details keep each boss visually alive at its enlarged scale.
        float anim = (float) Math.sin(now * (enraged ? .022f : .012f));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (e.bossType == BOSS_ROTTWEILER) {
            drawRottweilerDetails(c, e, x, y, s, now, anticipation, enraged);
        } else if (e.bossType == BOSS_BULLDOG) {
            drawMechBulldogDetails(c, e, x, y, s, now, anticipation, enraged);
        } else {
            drawDobermanDetails(c, e, x, y, s, now, anticipation, enraged);
        }
        p.setStyle(Paint.Style.FILL);
        if (e.bossType == BOSS_BULLDOG) drawBulldogCannonFlash(c, e, x, y, s, now);
        if (e.bossType == BOSS_DOBERMAN) {
            drawDobermanChargeFx(c, x, y, s, now, charge);
        }

        float barW = s * 2.3f;
        float barH = Math.max(4.5f, s * 0.07f);
        c.restore();
        float bx = x - barW * 0.5f;
        float by = y + s * 1.30f;
        p.setColor(Color.rgb(18, 22, 38));
        c.drawRoundRect(bx - 2f, by - 2f, bx + barW + 2f, by + barH + 2f, 5f, 5f, p);
        float healthFrac;
        int barColour;
        if (e.bossShieldHp > 0 && e.maxShieldHp > 0) {
            healthFrac = (e.bossShieldHp + e.hp) / (float) (e.maxShieldHp + e.maxHp);
            barColour = Color.rgb(75, 245, 135);
        } else {
            healthFrac = e.hp / (float) Math.max(1, e.maxHp);
            barColour = enraged ? Color.rgb(255, 65, 75) : coral;
        }
        healthFrac = Math.max(0f, Math.min(1f, healthFrac));
        p.setColor(barColour);
        c.drawRoundRect(bx, by, bx + barW * healthFrac, by + barH, 4f, 4f, p);
    }

    private void drawDog(Canvas c, Enemy e, int w, int h, long now) {
        if (e.isBoss) {
            drawAlphaHoundBoss(c, e, w, h, now);
            return;
        }
        float x = e.x * w, y = e.y * h;
        float s = Math.min(w, h) * .022f;
        if (e.specialType == SPECIAL_PHANTOM) {
            if (e.phantomDying) {
                long age = Math.max(0L, now - e.phantomDeathAt);
                float rise = Math.min(1f, age / (float) PHANTOM_RISE_MS);
                float sway = (float) Math.sin(age * .008f) * .014f * (1f - rise * .25f);
                float alphaFraction = age < 850L ? 1f
                        : Math.max(0f, 1f - (age - 850L) / (float) (PHANTOM_RISE_MS + PHANTOM_DISSOLVE_MS - 850L));
                int alpha = (int) (255f * alphaFraction);
                c.save();
                c.translate(sway * w, -rise * h * .19f);
                c.rotate(180f, x, y);
                c.saveLayerAlpha(x - s * 2f, y - s * 2f, x + s * 2f, y + s * 2f, alpha);
                drawDogBody(c, e, w, h, now);
                c.restore();
                c.restore();
                float ripY = y - rise * h * .19f - s * 1.15f + (rise > .78f ? (rise - .78f) * s * 1.4f : 0f);
                drawPhantomRip(c, x + sway * w, ripY, s, alpha, now, true);
            } else {
                int alpha = phantomVisibilityAlpha(e, now);
                c.saveLayerAlpha(x - s * 2.2f, y - s * 2.0f, x + s * 2.2f, y + s * 2.0f, alpha);
                drawBossGlow(c, x, y, s * 1.55f, Color.rgb(170, 80, 255), 90);
                drawDogBody(c, e, w, h, now);
                drawPhantomRip(c, x, y - s * 1.10f, s, 245, now, false);
                c.restore();
            }
            return;
        }
        if (e.specialType == SPECIAL_GRAVITY) {
            drawBossGlow(c, x, y, s * (e.gravityFalling ? 1.45f : 1.25f),
                    Color.rgb(95, 225, 255), e.gravityFalling ? 125 : 90);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, s * .10f));
            p.setColor(withAlpha(Color.rgb(115, 230, 255), 150 + (int) (45 * Math.sin(now * .012f))));
            c.drawCircle(x, y, s * 1.05f, p);
            p.setStyle(Paint.Style.FILL);
            if (e.gravityFalling) {
                float age = Math.max(0L, now - e.gravityHitAt);
                float rotation = (float) Math.sin(age * .006f + e.gravityWobblePhase) * 13f;
                c.save();
                c.rotate(rotation, x, y);
                drawDogBody(c, e, w, h, now);
                c.restore();
                return;
            }
        }
        drawDogBody(c, e, w, h, now);
    }

    private void drawPhantomRip(Canvas c, float x, float y, float s, int alpha, long now, boolean dying) {
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(12f, s * .72f));
        p.setColor(withAlpha(Color.rgb(210, 155, 255), alpha));
        p.setShadowLayer(Math.max(2f, s * .22f), 0f, 0f, withAlpha(Color.rgb(155, 55, 255), alpha));
        float wobble = (float) Math.sin(now * .006f) * s * .08f;
        c.drawText("R.I.P.", x + wobble, y + (dying ? s * .10f : 0f), p);
        p.clearShadowLayer();
        p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawDogBody(Canvas c, Enemy e, int w, int h, long now) {
        float x = e.x * w, y = e.y * h;
        float s = Math.min(w, h) * .022f;
        float damageFraction = e.maxHp > 1 ? (e.maxHp - e.hp) / (float) (e.maxHp - 1) : 0f;
        float wobble = damageFraction > 0f ? (float) Math.sin(now * .035f + e.col) * .035f * damageFraction : 0f;
        float balloonScale = e.maxHp > 1 ? 1f + damageFraction * .42f + wobble : 1f;
        float bankAngle = e.diving ? (e.rowDir * 12f) : (e.rowDir * 3.5f);

        c.save();
        c.translate(x, y);
        c.rotate(bankAngle);
        c.scale(balloonScale, balloonScale);
        c.translate(-x, -y);

        if (!e.canTeleport && Math.abs(e.x - e.trailX) + Math.abs(e.y - e.trailY) > .0003f) {
            p.setColor(withAlpha(rowColours[e.row], 95));
            p.setStrokeWidth(Math.max(2.2f, s * .28f));
            c.drawLine(e.trailX * w, e.trailY * h, x, y, p);
        }
        boolean flip = e.rowDir < 0f;
        if (flip) {
            c.save();
            c.scale(-1f, 1f, x, y);
        }
        boolean flashing = now < e.flashUntil;
        if (flashing) {
            p.setColor(withAlpha(white, 130));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, s * .14f));
            c.drawCircle(x, y, s * 1.28f, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (e.maxHp > 1) {
            p.setColor(withAlpha(white, 55 + (int) (damageFraction * 85)));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, s * .10f));
            c.drawOval(x - s * .58f, y - s * .34f, x - s * .12f, y - s * .02f, p);
            float flicker = (float) Math.sin(now * .045f + e.col * 1.7f + e.row);
            p.setStrokeWidth(Math.max(2f, s * .095f));
            p.setColor(withAlpha((flicker > 0f ? Color.rgb(120, 225, 255) : white),
                    105 + (int) (Math.abs(flicker) * 110)));
            for (int arc = 0; arc < 3; arc++) {
                float a = now * .012f + arc * 2.094f + e.col;
                float ax = x + (float) Math.cos(a) * s * .94f;
                float ay = y + (float) Math.sin(a) * s * .48f;
                float bx = x + (float) Math.cos(a + .22f) * s * 1.18f;
                float by = y + (float) Math.sin(a + .22f) * s * .68f;
                float cx = x + (float) Math.cos(a + .43f) * s * 1.02f;
                float cy = y + (float) Math.sin(a + .43f) * s * .88f;
                c.drawLine(ax, ay, bx, by, p);
                c.drawLine(bx, by, cx, cy, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
        int colour = flashing ? white : rowColours[e.row];
        int breed = Math.floorMod(e.row * 3 + e.col + wave - 1, 6);
        int[] coats = {
                Color.rgb(185, 125, 65),  // Labrador
                Color.rgb(225, 205, 165), // Beagle
                Color.rgb(70, 55, 48),    // Rottweiler
                Color.rgb(205, 165, 105), // German Shepherd
                Color.rgb(235, 225, 205), // Bulldog
                Color.rgb(150, 95, 55)    // Dachshund
        };
        if (!flashing) colour = coats[breed];

        // Rim accent for crisp AAA figure-ground separation
        p.setColor(withAlpha(Color.rgb(15, 22, 42), 140));
        c.drawOval(x - s * .95f, y - s * .50f, x + s * .95f, y + s * .53f, p);

        p.setColor(colour);
        c.drawOval(x - s * .9f, y - s * .45f, x + s * .9f, y + s * .48f, p);
        c.drawCircle(x + s * .83f, y - s * .28f, s * .43f, p);

        // Top coat highlight
        p.setColor(withAlpha(white, 48));
        c.drawOval(x - s * .65f, y - s * .42f, x + s * .45f, y - s * .14f, p);

        if (!flashing && (e.isBoss || (e.row + e.col) % 2 == 0)) {
            p.setColor(Color.rgb(85, 65, 55));
            c.drawCircle(x - s * .15f, y - s * .08f, s * .22f, p);
        }

        int earColour = flashing ? white : (breed == 2 ? Color.rgb(24, 20, 20)
                : breed == 4 ? Color.rgb(185, 155, 125) : colour);
        p.setColor(earColour);
        if (breed == 1 || breed == 4) {
            c.drawOval(x + s * .55f, y - s * .35f, x + s * 1.08f, y + s * .48f, p);
        } else if (breed == 5) {
            c.drawOval(x + s * .58f, y - s * .40f, x + s * 1.02f, y + s * .70f, p);
        } else {
            drawTriangle(c, x + s * .58f, y - s * .48f,
                    x + s * (breed == 3 ? .70f : .80f), y - s * (breed == 3 ? 1.12f : .92f),
                    x + s * 1.02f, y - s * .45f);
        }

        if (!flashing && breed == 2) {
            p.setColor(Color.rgb(190, 125, 65));
            c.drawCircle(x + s * .76f, y - s * .08f, s * .13f, p);
            c.drawCircle(x + s * .18f, y + s * .30f, s * .10f, p);
        } else if (!flashing && breed == 1) {
            p.setColor(Color.rgb(95, 55, 40));
            c.drawOval(x - s * .35f, y - s * .30f, x + s * .22f, y + s * .18f, p);
        } else if (!flashing && breed == 3) {
            p.setColor(Color.rgb(55, 42, 32));
            c.drawOval(x - s * .48f, y - s * .40f, x + s * .12f, y + s * .15f, p);
        }

        p.setColor(Color.rgb(35, 28, 35));
        c.drawCircle(x + s * 1.02f, y - s * .34f, s * .078f, p);
        p.setColor(white);
        c.drawCircle(x + s * 1.00f, y - s * .36f, s * .028f, p);
        p.setColor(Color.rgb(245, 215, 190));
        c.drawCircle(x + s * 1.2f, y - s * .12f, s * .17f, p);
        p.setColor(Color.rgb(45, 35, 35));
        c.drawCircle(x + s * 1.30f, y - s * .14f, s * .055f, p);

        float phase = (float) Math.sin(now * .018f + e.col * .7f + e.row);
        p.setColor(colour);
        p.setStrokeWidth(Math.max(2.2f, s * .22f));
        c.drawLine(x - s * .45f, y + s * .25f, x - s * .48f + phase * s * .28f, y + s * .85f, p);
        c.drawLine(x + s * .35f, y + s * .25f, x + s * .38f - phase * s * .28f, y + s * .85f, p);

        p.setStrokeWidth(Math.max(2.2f, s * .2f));
        float wagRate = breed == 0 ? .026f : breed == 4 ? .009f : .014f;
        float wagSize = breed == 0 ? .48f : breed == 5 ? .12f : .28f;
        c.drawLine(x - s * .78f, y - s * .12f, x - s * 1.35f,
                y - s * .35f + (float) Math.sin(now * wagRate + e.col) * s * wagSize, p);

        if (e.isBoss) {
            p.setColor(gold);
            c.drawRect(x + s * .45f, y - s * .48f, x + s * .66f, y + s * .12f, p);
        } else if (e.maxHp > 1) {
            p.setColor(e.hp > 1 ? gold : coral);
            c.drawRect(x - s * .35f, y + s * .18f, x + s * .52f, y + s * .36f, p);
            c.drawCircle(x + s * .52f, y + s * .38f, s * .11f, p);
        } else if (e.row >= 2) {
            p.setColor(blue);
            c.drawRect(x - s * .35f, y + s * .2f, x + s * .45f, y + s * .34f, p);
        }

        if (flip) c.restore();
        c.restore();

        if (e.isBoss) {
            float barW = s * 2.2f;
            float barH = Math.max(4f, s * 0.22f);
            float bx = x - barW * 0.5f;
            float by = y - s * 1.25f;
            p.setColor(Color.rgb(30, 35, 55));
            c.drawRect(bx, by, bx + barW, by + barH, p);
            float frac = Math.max(0f, Math.min(1f, e.hp / (float) e.maxHp));
            p.setColor(frac > 0.35f ? gold : coral);
            c.drawRect(bx, by, bx + barW * frac, by + barH, p);
        }
    }

    /** Black-and-white tuxedo Charlie with a thin outline shadow, muzzle flash, and optional 15s shield aura. */
    private void drawCharlie(Canvas c, float x, float y, long now) {
        float s = Math.min(getWidth(), getHeight()) * .033f;
        boolean golden = now < goldenFishUntil;
        if (golden) {
            c.save();
            c.translate(x, y);
            c.scale(2f, 2f);
            c.translate(-x, -y);
            float aura = s * (1.25f + .12f * (float) Math.sin(now * .025f));
            p.setColor(withAlpha(gold, 70));
            c.drawCircle(x, y, aura * 1.55f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, s * .18f));
            p.setColor(withAlpha(gold, 220));
            c.drawCircle(x, y, aura * 1.2f, p);
            p.setStyle(Paint.Style.FILL);
        }

        // Ground shadow under Charlie's craft
        p.setColor(withAlpha(Color.BLACK, 90));
        c.drawOval(x - s * 1.15f, y + s * 0.85f, x + s * 1.15f, y + s * 1.12f, p);

        boolean departing = levelTransition == TRANSITION_SHIP_EXIT;
        if (left || right || departing) {
            float flicker = 0.8f + 0.35f * (float) Math.sin(now * 0.05f);
            float flameScale = departing ? 1.8f : 1f;
            p.setColor(withAlpha(coral, 110));
            c.drawCircle(x, y + s * .98f, s * .38f * flicker * flameScale, p);
            p.setColor(coral);
            c.drawCircle(x, y + s * .95f, s * .26f * flicker * flameScale, p);
            p.setColor(gold);
            c.drawCircle(x, y + s * .90f, s * .15f * flicker * flameScale, p);
        }

        float wag = (float) Math.sin(now * .009f) * s * .5f;

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, s * 0.11f));
        p.setColor(withAlpha(outlineShadow, 175));
        c.drawCircle(x, y - s * .45f, s * .65f, p);
        c.drawOval(x - s * .78f, y - s * .38f, x + s * .78f, y + s * .58f, p);
        c.drawRoundRect(x - s * 1.38f, y + s * .29f, x + s * 1.38f, y + s * .93f, s * .24f, s * .24f, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(catBlack);
        p.setStrokeWidth(Math.max(3, s * .16f));
        c.drawLine(x + s * .55f, y + s * .3f, x + s * 1.25f, y + s * .05f + wag, p);
        p.setColor(catWhite);
        c.drawCircle(x + s * 1.25f, y + s * .05f + wag, s * .11f, p);

        p.setColor(catBlack);
        c.drawOval(x - s * .75f, y - s * .35f, x + s * .75f, y + s * .55f, p);
        c.drawCircle(x, y - s * .45f, s * .62f, p);

        p.setColor(catWhite);
        c.drawOval(x - s * .34f, y - s * .18f, x + s * .34f, y + s * .44f, p);
        c.drawCircle(x - s * .52f, y + s * .34f, s * .14f, p);
        c.drawCircle(x + s * .52f, y + s * .34f, s * .14f, p);

        p.setColor(isOvercharged(now) ? mint : coral);
        drawTriangle(c, x, y - s * .05f, x - s * .22f, y - s * .16f, x - s * .22f, y + s * .06f);
        drawTriangle(c, x, y - s * .05f, x + s * .22f, y - s * .16f, x + s * .22f, y + s * .06f);
        c.drawCircle(x, y - s * .05f, s * .06f, p);

        p.setColor(catBlack);
        drawTriangle(c, x - s * .48f, y - s * .72f, x - s * .18f, y - s * 1.35f, x - s * .02f, y - s * .62f);
        drawTriangle(c, x + s * .12f, y - s * .62f, x + s * .38f, y - s * 1.35f, x + s * .62f, y - s * .7f);

        p.setColor(Color.rgb(255, 165, 175));
        drawTriangle(c, x - s * .40f, y - s * .74f, x - s * .21f, y - s * 1.18f, x - s * .10f, y - s * .68f);
        drawTriangle(c, x + s * .18f, y - s * .68f, x + s * .37f, y - s * 1.18f, x + s * .52f, y - s * .72f);

        p.setColor(catWhite);
        c.drawCircle(x, y - s * .23f, s * .20f, p);
        p.setColor(mint);
        c.drawCircle(x - s * .22f, y - s * .46f, s * .085f, p);
        c.drawCircle(x + s * .22f, y - s * .46f, s * .085f, p);
        p.setColor(Color.rgb(20, 22, 30));
        c.drawCircle(x - s * .22f, y - s * .46f, s * .045f, p);
        c.drawCircle(x + s * .22f, y - s * .46f, s * .045f, p);
        p.setColor(white);
        c.drawCircle(x - s * .24f, y - s * .485f, s * .02f, p);
        c.drawCircle(x + s * .20f, y - s * .485f, s * .02f, p);

        p.setColor(Color.rgb(255, 145, 165));
        c.drawCircle(x, y - s * .27f, s * .045f, p);

        p.setColor(catWhite);
        p.setStrokeWidth(Math.max(1.5f, s * .045f));
        c.drawLine(x - s * .28f, y - s * .24f, x - s * .76f, y - s * .30f, p);
        c.drawLine(x - s * .28f, y - s * .18f, x - s * .74f, y - s * .14f, p);
        c.drawLine(x + s * .28f, y - s * .24f, x + s * .76f, y - s * .30f, p);
        c.drawLine(x + s * .28f, y - s * .18f, x + s * .74f, y - s * .14f, p);

        Shader oldShader = p.getShader();
        p.setShader(new LinearGradient(x, y + s * .32f, x, y + s * .9f,
                Color.rgb(80, 200, 255),
                Color.rgb(22, 105, 195),
                Shader.TileMode.CLAMP));
        c.drawRoundRect(x - s * 1.35f, y + s * .32f, x + s * 1.35f, y + s * .9f, s * .22f, s * .22f, p);
        p.setShader(oldShader);

        p.setColor(Color.rgb(165, 232, 255));
        c.drawRoundRect(x - s * .95f, y + s * .45f, x + s * .95f, y + s * .62f, s * .1f, s * .1f, p);
        p.setColor(isOvercharged(now) ? mint : gold);
        c.drawRect(x - s * .18f, y + s * .05f, x + s * .18f, y + s * .35f, p);

        if (now < muzzleFlashUntil) {
            float tFlash = Math.max(0f, Math.min(1f, (muzzleFlashUntil - now) / 135f));
            float fy = y - s * .02f;
            float rOuter = s * (0.35f + 0.45f * tFlash);
            int alpha = (int) (240 * tFlash);
            p.setColor(withAlpha(gold, alpha));
            drawTriangle(c, x - rOuter, fy, x + rOuter, fy, x, fy - rOuter * 1.45f);
            drawTriangle(c, x - rOuter * 1.25f, fy + rOuter * 0.25f, x + rOuter * 1.25f, fy + rOuter * 0.25f, x, fy - rOuter * 0.55f);
            p.setColor(withAlpha(white, alpha));
            c.drawCircle(x, fy, rOuter * 0.52f, p);
        }

        if (isShieldActive(now)) {
            long rem = shieldUntil - now;
            boolean blinkWarn = rem < 3000L && ((now / 110) & 1) == 0;
            if (!blinkWarn) {
                float pulse = 1f + 0.05f * (float) Math.sin(now * 0.015f);
                int shieldColour = now < goldShieldUntil
                        ? Color.rgb(255, 205, 45) : Color.rgb(65, 165, 255);
                p.setColor(withAlpha(shieldColour, 55));
                c.drawCircle(x, y + s * 0.05f, s * 1.62f * pulse, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(3f, s * 0.13f));
                p.setColor(withAlpha(shieldColour, 235));
                c.drawCircle(x, y + s * 0.05f, s * 1.62f * pulse, p);
                p.setStyle(Paint.Style.FILL);
            }
        }
        if (golden) {
            p.setColor(gold);
            p.setStrokeWidth(Math.max(2f, s * .10f));
            for (int i = 0; i < 6; i++) {
                float a = (float) (now * .006 + i * Math.PI / 3);
                float r = s * (1.55f + (i % 2) * .22f);
                c.drawLine(x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r,
                        x + (float) Math.cos(a) * (r + s * .35f), y + (float) Math.sin(a) * (r + s * .35f), p);
            }
            c.restore();
        }
    }

    private void drawGoldenFishBanner(Canvas c, int w, int h, long now) {
        boolean active = now < goldenFishUntil;
        float pulse = 1f + .045f * (float) Math.sin(now * .018f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setTextSize(h * (active ? .052f : .034f) * pulse);
        p.setColor(withAlpha(gold, active ? 245 : 150));
        c.drawText(active ? "GOLDEN FISH FRENZY!" : "GOLDEN POWER FADING", w * .5f, h * .16f, p);
        if (active) {
            p.setTextSize(h * .022f);
            p.setColor(white);
            long seconds = Math.max(0L, (goldenFishUntil - now + 999L) / 1000L);
            c.drawText(seconds + " SECONDS OF POWER", w * .5f, h * .195f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawTriangle(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3) {
        earPath.reset();
        earPath.moveTo(x1, y1);
        earPath.lineTo(x2, y2);
        earPath.lineTo(x3, y3);
        earPath.close();
        c.drawPath(earPath, p);
    }

    private void drawShield(Canvas c, Shield s, int w, int h) {
        if (s.hp <= 0) return;
        float left = s.x * w - s.width * w / 2f;
        float right = s.x * w + s.width * w / 2f;
        float top = s.y * h;
        float bottom = s.y * h + s.height * h;

        Shader oldShader = p.getShader();
        p.setShader(new LinearGradient(left, top, left, bottom,
                Color.rgb(105, 185, 225),
                Color.rgb(45, 95, 130),
                Shader.TileMode.CLAMP));
        c.drawRoundRect(left, top, right, bottom, 8, 8, p);
        p.setShader(oldShader);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(withAlpha(mint, 145));
        c.drawRoundRect(left, top, right, bottom, 8, 8, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(navy);
        for (int i = 0; i < 3; i++) {
            c.drawRect(left + i * s.width * w / 3f, top + s.height * h * .55f,
                    left + (i + 1) * s.width * w / 3f - 3, bottom, p);
        }

        if (s.hp <= 2) {
            p.setColor(navy);
            p.setStrokeWidth(2.5f);
            c.drawLine(s.x * w - s.width * w * 0.2f, top, s.x * w, top + s.height * h * 0.35f, p);
            if (s.hp == 1) {
                c.drawLine(s.x * w + s.width * w * 0.22f, top, s.x * w + s.width * w * 0.05f, top + s.height * h * 0.42f, p);
            }
        }

        float cx = s.x * w, cy = top + s.height * h * .46f;
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(12, Math.min(s.height * h * .58f, s.width * w * .48f)));
        p.setColor(s.hp == 1 ? coral : white);
        c.drawText(DIGITS[Math.min(s.hp, 5)], cx, cy - (p.ascent() + p.descent()) / 2f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawShot(Canvas c, Shot s, int w, int h, int colour, boolean isDogShot) {
        p.setColor(colour);
        p.setStrokeWidth(Math.max(3, h * .0045f));
        float x = s.x * w, y = s.y * h;
        float unit = Math.min(w, h);

        if (isDogShot) {
            if (s.missileStage == 6) {
                float len = unit * .022f;
                float mag = Math.max(.0001f, (float) Math.hypot(s.vx, s.v));
                float ux = s.vx / mag, uy = s.v / mag;
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(Math.max(3f, unit * .006f));
                p.setColor(withAlpha(Color.rgb(255, 125, 35), 105));
                c.drawLine(x - ux * len * 1.5f, y - uy * len * 1.5f, x, y, p);
                p.setStrokeWidth(Math.max(1.8f, unit * .003f));
                p.setColor(white);
                c.drawLine(x - ux * len, y - uy * len, x, y, p);
                p.setStrokeCap(Paint.Cap.BUTT);
            } else if (s.missileStage == 7) {
                float angle = (float) Math.toDegrees(Math.atan2(s.v, s.vx));
                float mw = unit * .0085f, mh = unit * .019f;
                c.save();
                c.translate(x, y);
                c.rotate(angle);
                drawBossGlow(c, 0f, 0f, mw * 2.8f, Color.rgb(255, 115, 35), 115);
                p.setColor(Color.rgb(205, 215, 225));
                c.drawRoundRect(-mh * .58f, -mw, mh * .58f, mw, mw * .45f, mw * .45f, p);
                p.setColor(coral);
                drawTriangle(c, mh * .35f, -mw * .85f, mh * .35f, mw * .85f, mh * .95f, 0f);
                p.setColor(gold);
                drawTriangle(c, -mh * .42f, -mw * .7f, -mh * .95f, -mw * 1.6f, -mh * .35f, -mw * .25f);
                drawTriangle(c, -mh * .42f, mw * .7f, -mh * .95f, mw * 1.6f, -mh * .35f, mw * .25f);
                p.setColor(withAlpha(gold, 210));
                c.drawLine(-mh * .65f, 0f, -mh * 1.8f, 0f, p);
                c.restore();
            } else if (s.missileStage == 1 || s.missileStage == 5) {
                float mw = unit * 0.011f;
                float mh = unit * 0.024f;
                p.setColor(withAlpha(Color.rgb(165, 175, 195), 115));
                c.drawCircle(x, y - mh * 1.75f, mw * 1.05f, p);
                p.setColor(withAlpha(Color.rgb(255, 145, 45), 185));
                c.drawCircle(x, y - mh * 1.15f, mw * 0.85f, p);

                p.setColor(Color.rgb(207, 216, 220));
                c.drawRect(x - mw, y - mh, x + mw, y + mh * 0.45f, p);
                p.setColor(coral);
                drawTriangle(c, x - mw * 1.15f, y + mh * 0.45f, x + mw * 1.15f, y + mh * 0.45f, x, y + mh * 1.35f);
                p.setColor(gold);
                drawTriangle(c, x - mw, y - mh, x - mw * 1.8f, y - mh * 1.3f, x - mw, y - mh * 0.35f);
                drawTriangle(c, x + mw, y - mh, x + mw * 1.8f, y - mh * 1.3f, x + mw, y - mh * 0.35f);
            } else if (s.missileStage == 2) {
                float mw = unit * 0.0068f;
                float mh = unit * 0.015f;
                float angleDeg = (float) Math.toDegrees(Math.atan2(s.v, s.vx)) - 90f;
                c.save();
                c.translate(x, y);
                c.rotate(angleDeg);
                p.setColor(withAlpha(Color.rgb(255, 160, 60), 160));
                c.drawCircle(0f, -mh * 1.1f, mw * 0.8f, p);
                p.setColor(gold);
                c.drawRect(-mw, -mh * 0.8f, mw, mh * 0.4f, p);
                p.setColor(coral);
                drawTriangle(c, -mw * 1.15f, mh * 0.4f, mw * 1.15f, mh * 0.4f, 0f, mh * 1.25f);
                c.restore();
            } else {
                float z = unit * 0.005f;
                p.setColor(withAlpha(coral, 110));
                c.drawCircle(x, y + h * 0.012f, z * 1.5f, p);
                p.setColor(colour);
                c.drawLine(x - z, y, x + z, y + h * 0.012f, p);
                c.drawLine(x + z, y + h * 0.012f, x - z, y + h * 0.024f, p);
            }
        } else if (s.missileStage == 3) {
            float mw = unit * .010f, mh = unit * .022f;
            float angleDeg = (float) Math.toDegrees(Math.atan2(s.vx, -s.v));
            c.save();
            c.translate(x, y);
            c.rotate(angleDeg);
            p.setColor(withAlpha(gold, 145));
            c.drawCircle(0f, mh * 1.15f, mw * .9f, p);
            p.setColor(white);
            c.drawRect(-mw, -mh * .4f, mw, mh, p);
            p.setColor(coral);
            drawTriangle(c, -mw * 1.2f, -mh * .4f, mw * 1.2f, -mh * .4f, 0f, -mh * 1.3f);
            p.setColor(gold);
            drawTriangle(c, -mw, mh * .25f, -mw * 1.7f, mh * 1.1f, -mw, mh);
            drawTriangle(c, mw, mh * .25f, mw * 1.7f, mh * 1.1f, mw, mh);
            c.restore();
        } else if (s.pawVisual) {
            float pr = unit * .014f;
            p.setColor(withAlpha(Color.rgb(105, 185, 255), 100));
            c.drawCircle(x, y, pr * 1.45f, p);
            float angleDeg = (float) Math.toDegrees(Math.atan2(s.vx, -s.v));
            drawPawPrint(c, x, y, pr, white, angleDeg);
        } else if (s.playerKind > 0) {
            float pr = unit * (s.playerKind == 1 ? .015f : .011f);
            p.setColor(withAlpha(s.playerKind == 3 ? gold : mint, 85));
            c.drawCircle(x, y, pr * 1.55f, p);
            p.setColor(s.playerKind == 3 ? gold : white);
            c.drawCircle(x, y, pr * .78f, p);
            float[] toeX = {-.62f, 0f, .62f}, toeY = {-.45f, -.72f, -.45f};
            for (int i = 0; i < 3; i++) c.drawCircle(x + toeX[i] * pr, y + toeY[i] * pr, pr * .36f, p);
        } else {
            p.setColor(withAlpha(colour, 90));
            c.drawLine(x, y - h * .014f, x, y + h * .014f, p);
            p.setColor(colour);
            c.drawLine(x, y - h * .012f, x, y + h * .012f, p);
        }
    }

    private void drawTopBone(Canvas c, float x, float y, long now) {
        float s = Math.min(getWidth(), getHeight()) * .020f;
        float bob = (float) Math.sin(now * 0.0105f) * s * .13f;
        float rock = (float) Math.sin(now * 0.0065f) * 7f;
        float cy = y + bob;
        int violet = Color.rgb(150, 105, 255);
        int ivory = Color.rgb(255, 250, 225);

        c.save();
        c.rotate(rock, x, cy);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(blue, 45));
        c.drawCircle(x, cy, s * 1.75f, p);
        p.setColor(withAlpha(violet, 48));
        c.drawCircle(x, cy, s * 1.38f, p);
        p.setColor(withAlpha(gold, 75));
        c.drawCircle(x, cy, s * 1.10f, p);

        // Dark edging gives the ivory bone a crisp silhouette against the playfield.
        p.setColor(navy);
        c.drawRoundRect(x - s * .88f, cy - s * .22f, x + s * .88f, cy + s * .22f,
                s * .20f, s * .20f, p);
        float lx = x - s * .86f, rx = x + s * .86f;
        c.drawCircle(lx, cy - s * .25f, s * .30f, p);
        c.drawCircle(lx, cy + s * .25f, s * .30f, p);
        c.drawCircle(rx, cy - s * .25f, s * .30f, p);
        c.drawCircle(rx, cy + s * .25f, s * .30f, p);

        p.setColor(gold);
        c.drawRoundRect(x - s * .83f, cy - s * .18f, x + s * .83f, cy + s * .18f,
                s * .17f, s * .17f, p);
        c.drawCircle(lx, cy - s * .23f, s * .25f, p);
        c.drawCircle(lx, cy + s * .23f, s * .25f, p);
        c.drawCircle(rx, cy - s * .23f, s * .25f, p);
        c.drawCircle(rx, cy + s * .23f, s * .25f, p);
        p.setColor(ivory);
        c.drawRoundRect(x - s * .78f, cy - s * .13f, x + s * .78f, cy + s * .13f,
                s * .12f, s * .12f, p);
        c.drawCircle(lx, cy - s * .20f, s * .19f, p);
        c.drawCircle(lx, cy + s * .20f, s * .19f, p);
        c.drawCircle(rx, cy - s * .20f, s * .19f, p);
        c.drawCircle(rx, cy + s * .20f, s * .19f, p);

        // Small moving star glints, not a large distracting particle effect.
        p.setColor(withAlpha(white, 190));
        p.setStrokeWidth(Math.max(1.2f, s * .055f));
        p.setStrokeCap(Paint.Cap.ROUND);
        float sparkle = (float) Math.sin(now * .008f);
        float sx = x + s * (1.30f + sparkle * .08f);
        float sy = cy - s * .82f;
        c.drawLine(sx - s * .10f, sy, sx + s * .10f, sy, p);
        c.drawLine(sx, sy - s * .10f, sx, sy + s * .10f, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    private void drawBonusMouse(Canvas c, float x, float y, long now) {
        float s = Math.min(getWidth(), getHeight()) * .024f;
        float bob = (float) Math.cos(now * .012f) * s * .12f;
        float run = (float) Math.sin(now * .020f);
        boolean flip = mouseDir < 0f;
        float cy = y + bob;
        int fur = Color.rgb(190, 202, 225);
        int furLight = Color.rgb(225, 232, 246);
        int innerEar = Color.rgb(220, 145, 190);
        int violet = Color.rgb(150, 105, 255);

        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(blue, 48));
        c.drawCircle(x, cy, s * 1.72f, p);
        p.setColor(withAlpha(violet, 45));
        c.drawCircle(x, cy, s * 1.34f, p);
        p.setColor(withAlpha(gold, 42));
        c.drawCircle(x, cy, s * .98f, p);

        c.save();
        if (flip) c.scale(-1f, 1f, x, cy);

        // Curled tail with a gold highlight and a gentle running sway.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(2f, s * .105f));
        p.setColor(Color.rgb(125, 145, 185));
        float tailY = cy + s * .18f + run * s * .05f;
        c.drawLine(x - s * .62f, tailY, x - s * 1.00f, tailY - s * .12f,
                p);
        c.drawLine(x - s * 1.00f, tailY - s * .12f, x - s * 1.22f,
                tailY - s * .34f + run * s * .10f, p);
        p.setStrokeWidth(Math.max(1f, s * .035f));
        p.setColor(gold);
        c.drawLine(x - s * .94f, tailY - s * .14f, x - s * 1.16f,
                tailY - s * .32f + run * s * .10f, p);
        p.setStyle(Paint.Style.FILL);

        // Ears first, then head and muzzle.
        p.setColor(navy);
        c.drawCircle(x - s * .38f, cy - s * .48f, s * .34f, p);
        c.drawCircle(x + s * .22f, cy - s * .48f, s * .34f, p);
        p.setColor(fur);
        c.drawCircle(x - s * .38f, cy - s * .48f, s * .28f, p);
        c.drawCircle(x + s * .22f, cy - s * .48f, s * .28f, p);
        p.setColor(innerEar);
        c.drawCircle(x - s * .38f, cy - s * .48f, s * .17f, p);
        c.drawCircle(x + s * .22f, cy - s * .48f, s * .17f, p);

        p.setColor(navy);
        c.drawOval(x - s * .80f, cy - s * .43f, x + s * .77f, cy + s * .47f, p);
        p.setColor(fur);
        c.drawOval(x - s * .75f, cy - s * .40f, x + s * .72f, cy + s * .42f, p);
        p.setColor(furLight);
        c.drawOval(x - s * .48f, cy - s * .31f, x + s * .56f, cy + s * .31f, p);

        // Large expressive eye, tiny nose and soft muzzle.
        p.setColor(white);
        c.drawCircle(x + s * .43f, cy - s * .10f, s * .14f, p);
        p.setColor(navy);
        c.drawCircle(x + s * .47f, cy - s * .09f, s * .075f, p);
        p.setColor(white);
        c.drawCircle(x + s * .49f, cy - s * .13f, s * .027f, p);
        p.setColor(Color.rgb(245, 170, 195));
        c.drawCircle(x + s * .73f, cy + s * .02f, s * .105f, p);
        p.setColor(navy);
        p.setStrokeWidth(Math.max(1f, s * .035f));
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(x + s * .55f, cy + s * .17f, x + s * .78f, cy + s * .20f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(gold);
        c.drawCircle(x - s * .25f, cy + s * .32f, s * .055f, p);

        c.restore();

        // Two small star glints reinforce the cosmic bonus look.
        p.setColor(withAlpha(white, 190));
        p.setStrokeWidth(Math.max(1.2f, s * .05f));
        p.setStrokeCap(Paint.Cap.ROUND);
        float twinkle = .75f + .25f * (float) Math.sin(now * .009f);
        float sx = x - s * 1.18f;
        float sy = cy - s * .82f;
        c.drawLine(sx - s * .09f * twinkle, sy, sx + s * .09f * twinkle, sy, p);
        c.drawLine(sx, sy - s * .09f * twinkle, sx, sy + s * .09f * twinkle, p);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawBoneDrop(Canvas c, BoneDrop d, int w, int h, long now) {
        float x = d.x * w, y = d.y * h;
        float s = Math.min(w, h) * .033f;
        float spin = (float) Math.sin(now * 0.01f + d.seed) * 0.22f;

        c.save();
        c.rotate((float) Math.toDegrees(spin), x, y);
        drawBoneCollectable(c, x, y, s * 1.10f, now);
        c.restore();

        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(11f, s * 0.68f));
        p.setColor(gold);
        c.drawText("+" + d.points, x, y - s * 0.65f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawShieldDrop(Canvas c, ShieldDrop sd, int w, int h, long now) {
        float x = sd.x * w, y = sd.y * h;
        float s = Math.min(w, h) * .022f;
        float sway = (float) Math.sin(now * 0.009f + sd.seed) * 6f;
        c.save();
        c.rotate(sway, x, y);
        drawTouchCollectableIcon(c, -6, x, y, s * .78f, now);
        c.restore();
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(10f, s * .62f));
        p.setColor(Color.rgb(65, 165, 255));
        c.drawText("15S", x, y - s * 1.25f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawParachuteCat(Canvas c, ParachuteCat pc, int w, int h, long now) {
        float x = pc.x * w, y = pc.y * h;
        float s = Math.min(w, h) * .022f;
        float tilt = (float) Math.sin(now * 0.005f + pc.seed) * 7f;

        c.save();
        c.rotate(tilt, x, y);

        float canopyY = y - s * 1.75f;
        float canopyR = s * 1.35f;
        p.setColor(coral);
        c.drawArc(x - canopyR, canopyY - canopyR * 0.7f, x + canopyR, canopyY + canopyR * 0.7f, 180f, 180f, true, p);
        p.setColor(gold);
        c.drawArc(x - canopyR * 0.55f, canopyY - canopyR * 0.7f, x + canopyR * 0.55f, canopyY + canopyR * 0.7f, 180f, 180f, true, p);

        p.setColor(white);
        p.setStrokeWidth(Math.max(1.5f, s * 0.07f));
        c.drawLine(x - canopyR * 0.82f, canopyY, x - s * 0.35f, y - s * 0.45f, p);
        c.drawLine(x + canopyR * 0.82f, canopyY, x + s * 0.35f, y - s * 0.45f, p);

        p.setColor(catBlack);
        c.drawCircle(x, y, s * 0.65f, p);
        drawTriangle(c, x - s * 0.55f, y - s * 0.25f, x - s * 0.25f, y - s * 0.95f, x - s * 0.05f, y - s * 0.45f);
        drawTriangle(c, x + s * 0.05f, y - s * 0.45f, x + s * 0.25f, y - s * 0.95f, x + s * 0.55f, y - s * 0.25f);
        p.setColor(mint);
        c.drawCircle(x - s * 0.22f, y - s * 0.08f, s * 0.11f, p);
        c.drawCircle(x + s * 0.22f, y - s * 0.08f, s * 0.11f, p);
        p.setColor(catWhite);
        c.drawCircle(x, y + s * 0.22f, s * 0.25f, p);

        c.restore();

        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(10f, s * 0.62f));
        p.setColor(mint);
        c.drawText("+1 LIFE", x, y - s * 2.55f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawBlasts(Canvas c, int w, int h, long now) {
        float unit = Math.min(w, h);
        Iterator<Blast> bi = blasts.iterator();
        while (bi.hasNext()) {
            Blast b = bi.next();
            long elapsed = now - b.startedAt;
            long dur = b.shockwave ? MEGA_BLAST_MS : (b.big ? CHARLIE_BLAST_MS : DOG_BLAST_MS);
            if (elapsed >= dur) {
                bi.remove();
                continue;
            }
            float t = elapsed / (float) dur;
            float cx = b.x * w, cy = b.y * h;
            int alpha = (int) (255 * (1f - t));

            if (b.flashOnly) {
                float rFlash = unit * (.04f + .26f * (float) Math.sqrt(t));
                p.setColor(withAlpha(white, Math.max(0, (int) (225 * (1f - t)))));
                c.drawCircle(cx, cy, rFlash, p);
                continue;
            }

            if (b.shockwave) {
                float rWave = unit * (.03f + .24f * (float) Math.sqrt(t));
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(4f, unit * .018f * (1f - t * .6f)));
                p.setColor(withAlpha(gold, alpha));
                c.drawCircle(cx, cy, rWave, p);
                p.setStrokeWidth(Math.max(2f, unit * .009f * (1f - t * .6f)));
                p.setColor(withAlpha(white, Math.max(0, (int) (220 * (1f - t)))));
                c.drawCircle(cx, cy, rWave * .72f, p);
                p.setStyle(Paint.Style.FILL);
                continue;
            }

            float maxR = unit * (b.big ? 0.13f : 0.055f);
            if (t < 0.25f) {
                float rCore = maxR * (0.25f + 0.75f * (t / 0.25f));
                p.setColor(withAlpha(white, alpha));
                c.drawCircle(cx, cy, rCore * 0.55f, p);
                p.setColor(withAlpha(b.colour == 0 ? coral : b.colour, alpha));
                c.drawCircle(cx, cy, rCore * 0.85f, p);
            }

            int count = b.big ? 14 : 8;
            float dist = maxR * (0.25f + 0.85f * t);
            float sparkSize = Math.max(3f, unit * (b.big ? 0.011f : 0.0065f) * (1f - t * 0.5f));
            for (int i = 0; i < count; i++) {
                double angle = b.seedAngle + (i * Math.PI * 2.0) / count;
                float px = cx + (float) Math.cos(angle) * dist;
                float py = cy + (float) Math.sin(angle) * dist + (t * t * maxR * 0.25f);
                int sparkCol = (i % 2 == 0) ? (b.colour == 0 ? gold : b.colour) : (b.colour == 0 ? coral : white);
                p.setColor(withAlpha(sparkCol, alpha));
                c.drawCircle(px, py, sparkSize, p);
            }
        }
    }

    private void drawPopups(Canvas c, int w, int h, long now) {
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        for (Popup pop : popups) {
            float t = Math.max(0f, Math.min(1f, pop.life / pop.maxLife));
            int alpha = (int) (255 * t);
            float py = pop.y * h;
            p.setTextSize(Math.max(13f, h * 0.025f));
            p.setColor(withAlpha(Color.rgb(10, 14, 28), alpha));
            c.drawText(pop.text, pop.x * w + 1.5f, py + 1.5f, p);
            p.setColor(withAlpha(pop.colour, alpha));
            c.drawText(pop.text, pop.x * w, py, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawBossVictoryOverlay(Canvas c, int w, int h, long now) {
        Typeface oldTypeface = p.getTypeface();
        Paint.Align oldAlign = p.getTextAlign();
        long elapsed = Math.max(0L, now - bossVictoryStartedAt);
        float progress = Math.min(1f, elapsed / (float) BOSS_SCORE_COUNT_MS);
        float eased = 1f - (1f - progress) * (1f - progress);
        int shown = Math.min(bossVictoryBonus, Math.round(bossVictoryBonus * eased));
        if (elapsed >= BOSS_SCORE_COUNT_MS) shown = bossVictoryBonus;
        float cx = w * 0.5f, cy = h * 0.47f;
        float pulse = elapsed >= BOSS_SCORE_COUNT_MS
                ? 1f + .035f * (float) Math.sin((elapsed - BOSS_SCORE_COUNT_MS) * .012f)
                : 1f + .018f * (float) Math.sin(now * .035f);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(24f, h * .055f));
        p.setColor(withAlpha(white, 245));
        p.setShadowLayer(Math.max(4f, h * .012f), 0f, 0f, Color.rgb(255, 115, 35));
        c.drawText("BOSS DEFEATED!", cx, cy - h * .075f, p);
        p.clearShadowLayer();
        c.save();
        c.scale(pulse, pulse, cx, cy + h * .015f);
        p.setTextSize(Math.max(42f, h * .105f));
        p.setColor(Color.rgb(105, 58, 12));
        c.drawText("+" + formatBossScore(shown), cx + 3f, cy + h * .035f + 4f, p);
        p.setColor(Color.rgb(255, 238, 165));
        p.setShadowLayer(Math.max(5f, h * .016f), 0f, 0f, Color.rgb(255, 170, 35));
        c.drawText("+" + formatBossScore(shown), cx, cy + h * .035f, p);
        p.clearShadowLayer();
        c.restore();
        p.setTextSize(Math.max(13f, h * .024f));
        p.setColor(withAlpha(white, 230));
        c.drawText("BOSS BONUS", cx, cy + h * .095f, p);
        p.setTextAlign(oldAlign);
        p.setTypeface(oldTypeface);
    }

    private void drawAllLivesLost(Canvas c, int w, int h, long now) {
        long elapsed = Math.max(0L, now - allLivesLostAt);
        float t = Math.min(1f, elapsed / (float) ALL_LIVES_LOST_MS);

        if (pixelBannerBmp == null) {
            pixelBannerBmp = Bitmap.createBitmap(180, 64, Bitmap.Config.ARGB_8888);
            pixelBannerCanvas = new Canvas(pixelBannerBmp);
        }
        pixelBannerBmp.eraseColor(Color.TRANSPARENT);

        boolean oldAA = p.isAntiAlias();
        p.setAntiAlias(false);
        p.setTypeface(condensedBold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(28f);
        p.setColor(coral);
        pixelBannerCanvas.drawText("ALL LIVES LOST", 90f, 34f, p);
        p.setTextSize(13f);
        p.setColor(white);
        pixelBannerCanvas.drawText("CHARLIE IS OUT", 90f, 54f, p);
        p.setAntiAlias(oldAA);

        float scale = 0.45f + 0.95f * t;
        float bw = w * 0.72f * scale;
        float bh = bw * (64f / 180f);
        float cx = w * 0.5f;
        float cy = h * 0.46f;
        pixelBannerDst.set(cx - bw * 0.5f, cy - bh * 0.5f, cx + bw * 0.5f, cy + bh * 0.5f);

        boolean oldFilter = p.isFilterBitmap();
        p.setFilterBitmap(false);
        c.drawBitmap(pixelBannerBmp, null, pixelBannerDst, p);
        p.setFilterBitmap(oldFilter);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawGameOver(Canvas c, int w, int h, long now) {
        long elapsed = Math.max(0L, now - gameOverAt);
        float animT = Math.min(1f, elapsed / (float) GAME_OVER_ANIM_MS);
        float eased = 1f - (1f - animT) * (1f - animT) * (1f - animT);

        p.setColor(withAlpha(navy, (int) (135 * eased)));
        c.drawRect(0, 0, w, h, p);

        float cx = w * 0.5f, cy = h * 0.5f;
        float scale = 0.35f + 0.65f * eased;
        float pulse = (animT >= 1f) ? (1f + 0.025f * (float) Math.sin(now * 0.008f)) : 1f;
        float totalScale = scale * pulse;

        c.save();
        c.translate(cx, cy);
        c.scale(totalScale, totalScale);
        c.translate(-cx, -cy);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(coral);
        p.setTextSize(Math.max(24f, h * .068f));
        c.drawText("GAME OVER", cx, cy - h * .05f, p);

        p.setColor(white);
        p.setTextSize(Math.max(16f, h * .034f));
        c.drawText("FINAL SCORE  " + score + "  (" + DIFF_UPPER[difficulty] + ")", cx, cy + h * .025f, p);

        if (newRecord) {
            p.setColor(gold);
            c.drawText("NEW HIGH SCORE!", cx, cy + h * .072f, p);
        }

        if (elapsed >= GAME_OVER_LOCK_MS) {
            p.setColor(mint);
            p.setTextSize(Math.max(14f, h * .026f));
            c.drawText("PRESS OK FOR TITLE", cx, cy + h * .125f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
        c.restore();
    }

    private int withAlpha(int colour, int alpha) {
        return (colour & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    private void awardEnemyPoints(int basePoints, long now) {
        killStreak = now <= comboUntil ? killStreak + 1 : 1;
        comboUntil = now + 2200L;
        int streakMult = killStreak >= 8 ? 3 : killStreak >= 4 ? 2 : 1;
        int frenzyMult = now < scoreFrenzyUntil ? 2 : 1;
        score += basePoints * streakMult * frenzyMult;
        if (streakMult > 1) addPopup(playerX, playerY - .09f, streakMult + "X COMBO!", gold);
    }

    private Enemy nearestEnemy(float sx, float sy) {
        Enemy best = null;
        float bestDist = Float.MAX_VALUE;
        for (Enemy e : enemies) {
            if (isSpecialEnemyAnimating(e) || (e.specialType == SPECIAL_PHANTOM
                    && !isPhantomVulnerable(e, SystemClock.uptimeMillis()))) continue;
            float d = (e.x - sx) * (e.x - sx) + (e.y - sy) * (e.y - sy);
            if (d < bestDist) { bestDist = d; best = e; }
        }
        return best;
    }

    private String powerName(int power) {
        switch (power) {
            case POWER_MISSILES: return "HEAT MISSILES";
            case POWER_TRIPLE: return "TRIPLE PAW";
            case POWER_PAW_BOMB: return "PAW BOMB";
            case POWER_FREEZE: return "FREEZE PAW";
            case POWER_MAGNET: return "YARN MAGNET";
            case POWER_GOLD_SHIELD: return "GOLD PAW SHIELD";
            case POWER_LIGHTNING: return "LIGHTNING STRIKE";
            case POWER_MEGA_LASER: return "MEGA LASER";
            case POWER_SCORE_FRENZY: return "SCORE FRENZY 2X";
            case POWER_GOLDEN_FISH: return "GOLDEN FISH FRENZY";
            case POWER_INFERNO: return "INFERNO FLAMES";
            default: return "POWER UP";
        }
    }

    /** A weapon hit on the flying bonus bone creates its normal reward drop. */
    private boolean hitBonusBoneAt(float x, float y, float radiusX, float radiusY, long now) {
        if (boneX < 0f || Math.abs(x - boneX) >= radiusX || Math.abs(y - boneY) >= radiusY) {
            return false;
        }
        float hitX = boneX;
        float hitY = boneY;
        addBlast(hitX, hitY, gold, false, now);
        dropNormalBonusBoneReward(hitX, hitY, now);
        boneX = -1f;
        lastBone = now;
        return true;
    }

    /** A weapon hit on the flying mouse releases the same parachute-cat reward as a bullet. */
    private boolean hitBonusMouseAt(float x, float y, float radiusX, float radiusY, long now) {
        if (mouseX < 0f || Math.abs(x - mouseX) >= radiusX || Math.abs(y - mouseY) >= radiusY) {
            return false;
        }
        float hitX = mouseX;
        float hitY = mouseY;
        addBlast(hitX, hitY, mint, false, now);
        parachuteCats.add(new ParachuteCat(hitX, hitY));
        addPopup(hitX, hitY - 0.02f, "PARACHUTE CAT!", mint);
        playSound(PRIO_NOTE, SND_BONE_APPEAR);
        mouseX = -1f;
        lastMouse = now;
        return true;
    }

    /** Area weapons can collect either flying bonus when it lies inside the blast. */
    private void hitBonusCollectablesInBlast(float cx, float cy, float radiusX,
                                             float radiusY, long now) {
        if (boneX >= 0f) {
            float dx = (boneX - cx) / radiusX;
            float dy = (boneY - cy) / radiusY;
            if (dx * dx + dy * dy <= 1f) {
                hitBonusBoneAt(boneX, boneY, .001f, .001f, now);
            }
        }
        if (mouseX >= 0f) {
            float dx = (mouseX - cx) / radiusX;
            float dy = (mouseY - cy) / radiusY;
            if (dx * dx + dy * dy <= 1f) {
                hitBonusMouseAt(mouseX, mouseY, .001f, .001f, now);
            }
        }
    }

    private void updateInfernoShots(long now, float dt) {
        if (now < infernoUntil && now >= nextInfernoShotAt && !charlieDown(now)) {
            nextInfernoShotAt = now + INFERNO_SHOT_INTERVAL_MS;
            int direction = random.nextInt(3) - 1; // left, centre or right, chosen independently for every flame
            InfernoShot flame = new InfernoShot(playerX, playerY - .045f,
                    direction * .000067f, -.00086f);
            infernoShots.add(flame);
        }

        Iterator<InfernoShot> it = infernoShots.iterator();
        while (it.hasNext()) {
            InfernoShot flame = it.next();
            flame.x += flame.vx * dt;
            flame.y += flame.vy * dt;
            if (flame.y < .075f || flame.x < -.04f || flame.x > 1.04f) {
                it.remove();
                continue;
            }
            if (hitBonusBoneAt(flame.x, flame.y, .036f, .034f, now)
                    || hitBonusMouseAt(flame.x, flame.y, .038f, .036f, now)) {
                it.remove();
                continue;
            }
            boolean hit = false;
            Iterator<Enemy> enemiesIt = enemies.iterator();
            while (enemiesIt.hasNext()) {
                Enemy enemy = enemiesIt.next();
                if (isSpecialEnemyAnimating(enemy)
                        || (enemy.specialType == SPECIAL_PHANTOM && !isPhantomVulnerable(enemy, now))) continue;
                if (Math.abs(flame.x - enemy.x) < (enemy.isBoss ? .052f : .029f)
                        && Math.abs(flame.y - enemy.y) < (enemy.isBoss ? .050f : .036f)) {
                    if (enemy.specialType == SPECIAL_GRAVITY) {
                        beginGravityFall(enemy, now);
                        hit = true;
                        break;
                    }
                    if (enemy.specialType == SPECIAL_PHANTOM) {
                        beginPhantomDeath(enemy, now);
                        hit = true;
                        break;
                    }
                    damageEnemy(enemy, 1, now);
                    enemy.flashUntil = now + 95L;
                    if (enemy.hp <= 0) {
                        enemiesIt.remove();
                        if (enemy.isBoss) spawnBossDeathSparks(enemy, now);
                        int pts = enemy.isBoss ? 250 + wave * 40 : (4 - enemy.row) * 10 * enemy.maxHp;
                        awardEnemyPoints(pts, now);
                        addBlast(enemy.x, enemy.y,
                                enemy.isBoss ? gold : Color.rgb(255, 120, 45), enemy.isBoss, now);
                        addPopup(enemy.x, enemy.y - .02f, "+" + pts, gold);
                        if (enemy.isBoss) {
                            addBlast(enemy.x, enemy.y, white, true, now);
                            triggerShake(now, 1.2f);
                            hitStopUntil = now + HIT_STOP_MS;
                            playSound(PRIO_OVER, SND_MEGA_BOOM);
                        }
                    } else {
                        addBlast(enemy.x, enemy.y, Color.rgb(255, 135, 45), false, now);
                    }
                    hit = true;
                    break;
                }
            }
            if (hit) it.remove();
        }
    }

    private void drawInfernoShots(Canvas c, int w, int h, long now) {
        float unit = Math.min(w, h);
        for (InfernoShot flame : infernoShots) {
            float x = flame.x * w, y = flame.y * h;
            float angle = (float) Math.toDegrees(Math.atan2(flame.vx, -flame.vy));
            c.save();
            c.rotate(angle, x, y);
            // These are weapon projectiles, not collectible drops, so retain their own compact size.
            drawInfernoFlameIcon(c, x, y, unit * .0525f, now + flame.seedOffset);
            c.restore();
        }
    }

    private void activatePower(int type, long now) {
        if (type == -4) {
            shieldUntil = now + SHIELD_DURATION_MS;
            goldShieldUntil = 0L;
            overchargeUntil = now + OVERCHARGE_DURATION_MS;
            addPopup(playerX, playerY - .06f, "MEGA POWER!", mint);
        } else if (type == -5) {
            rapidFireUntil = now + 10000L;
            addPopup(playerX, playerY - .06f, "RAPID PAWS!", mint);
        } else if (type == -7) {
            overchargeUntil = now + OVERCHARGE_DURATION_MS;
            addPopup(playerX, playerY - .06f, "YARN OVERCHARGE!", mint);
        } else if (type == POWER_MISSILES) {
            storedMissiles++;
            addPopup(playerX, playerY - .06f, "MISSILE STORED  x" + storedMissiles, gold);
        } else if (type == POWER_TRIPLE) {
            tripleShotUntil = now + TRIPLE_PAW_DURATION_MS;
            addPopup(playerX, playerY - .06f, "TRIPLE PAW!", mint);
        } else if (type == POWER_PAW_BOMB) {
            storedBombs++;
            addPopup(playerX, playerY - .06f, "PAW BOMB STORED  x" + storedBombs, coral);
        } else if (type == POWER_FREEZE) {
            freezeUntil = now + FREEZE_DURATION_MS;
            addPopup(playerX, playerY - .06f, "DOGS FROZEN!", Color.rgb(130, 220, 255));
        } else if (type == POWER_MAGNET) {
            long dur = MAGNET_MIN_DURATION_MS + random.nextInt((int) (MAGNET_MAX_DURATION_MS - MAGNET_MIN_DURATION_MS + 1L));
            magnetUntil = now + dur;
            addPopup(playerX, playerY - .06f, "YARN MAGNET!", mint);
        } else if (type == POWER_GOLD_SHIELD) {
            shieldUntil = now + SHIELD_DURATION_MS;
            goldShieldUntil = shieldUntil;
            reflectUntil = now + REFLECT_DURATION_MS;
            addPopup(playerX, playerY - .06f, "GOLD SHIELD & REFLECT!", gold);
        } else if (type == POWER_LIGHTNING) {
            storedLightning++;
            addPopup(playerX, playerY - .06f, "LIGHTNING STORED  x" + storedLightning,
                    Color.rgb(120, 220, 255));
        } else if (type == POWER_INFERNO) {
            storedInferno++;
            addPopup(playerX, playerY - .06f, "INFERNO STORED  x" + storedInferno, Color.rgb(255, 135, 45));
        } else if (type == POWER_MEGA_LASER) {
            megaLaserUntil = now + MEGA_LASER_DURATION_MS;
            addPopup(playerX, playerY - .06f, "MEGA LASER!", blue);
        } else if (type == POWER_SCORE_FRENZY) {
            scoreFrenzyUntil = now + SCORE_FRENZY_DURATION_MS;
            addPopup(playerX, playerY - .06f, "SCORE FRENZY 2X!", gold);
        } else if (type == POWER_GOLDEN_FISH) {
            goldenFishUntil = now + GOLDEN_FISH_DURATION_MS;
            goldenFishEndFlashUntil = 0L;
            nextGoldenShotAt = now;
            addBlast(playerX, playerY, gold, true, now);
            triggerShake(now, .75f);
            addPopup(playerX, playerY - .07f, "GOLDEN FISH FRENZY!", gold);
            playSound(PRIO_LIFE, SND_GOLDEN);
            return;
        }
        playSound(PRIO_LIFE, SND_CHEAT);
    }

    private int getStoredWeaponCount(int type) {
        if (type == POWER_PAW_BOMB) return storedBombs;
        if (type == POWER_LIGHTNING) return storedLightning;
        if (type == POWER_MISSILES) return storedMissiles;
        if (type == POWER_INFERNO) return storedInferno;
        return 0;
    }

    private void removeStoredWeapon(int type) {
        if (type == POWER_PAW_BOMB) storedBombs = Math.max(0, storedBombs - 1);
        else if (type == POWER_LIGHTNING) storedLightning = Math.max(0, storedLightning - 1);
        else if (type == POWER_MISSILES) storedMissiles = Math.max(0, storedMissiles - 1);
        else if (type == POWER_INFERNO) storedInferno = Math.max(0, storedInferno - 1);
    }

    private int countAvailableWeaponTypes() {
        int count = 0;
        if (storedBombs > 0) count++;
        if (storedLightning > 0) count++;
        if (storedMissiles > 0) count++;
        if (storedInferno > 0) count++;
        return count;
    }

    private int weaponTypeAtAvailableIndex(int index) {
        int current = 0;
        if (storedBombs > 0) { if (current++ == index) return POWER_PAW_BOMB; }
        if (storedLightning > 0) { if (current++ == index) return POWER_LIGHTNING; }
        if (storedMissiles > 0) { if (current++ == index) return POWER_MISSILES; }
        if (storedInferno > 0) { if (current++ == index) return POWER_INFERNO; }
        return -1;
    }

    private String weaponName(int type) {
        if (type == POWER_PAW_BOMB) return "BOMB";
        if (type == POWER_LIGHTNING) return "LIGHTNING";
        if (type == POWER_MISSILES) return "MISSILES";
        if (type == POWER_INFERNO) return "INFERNO";
        return "WEAPON";
    }

    private void requestWeaponSelection() {
        int available = countAvailableWeaponTypes();
        if (available == 0) return;
        if (available == 1) {
            selectedWeaponType = weaponTypeAtAvailableIndex(0);
            playSound(PRIO_NOTE, SND_BONE_APPEAR);
            return;
        }
        weaponSelectIndex = 0;
        if (selectedWeaponType != -1) {
            for (int i = 0; i < available; i++) {
                if (weaponTypeAtAvailableIndex(i) == selectedWeaponType) weaponSelectIndex = i;
            }
        }
        weaponSelectOpen = true;
        paused = true;
        left = false;
        right = false;
        stopSounds();
    }

    private void fireStoredWeapon(int type, long now) {
        if (type == POWER_MISSILES) {
            for (int i = -1; i <= 1; i++) {
                Shot missile = new Shot(playerX + i * .03f, playerY - .04f, -.0009f);
                missile.vx = i * .00025f;
                missile.missileStage = 3;
                shots.add(missile);
            }
            addPopup(playerX, playerY - .06f, "HEAT MISSILES!", gold);
        } else if (type == POWER_PAW_BOMB) {
            pawBombs.add(new PawBomb(playerX, playerY));
            addPopup(playerX, playerY - .06f, "PAW BOMB LAUNCHED!", coral);
        } else if (type == POWER_LIGHTNING) {
            triggerShake(now, 1.15f);
            ArrayList<Enemy> targets = new ArrayList<>();
            for (Enemy enemy : enemies) if (!enemy.isBoss) targets.add(enemy);
            Collections.shuffle(targets, random);
            int count = Math.min(8, targets.size());
            int strikeIndex = 0;
            for (int i = 0; i < count; i++) {
                Enemy target = targets.get(i);
                lightningStrikes.add(new LightningStrike(target, now + 180L + strikeIndex * 95L,
                        random.nextFloat() * 10000f));
                strikeIndex++;
            }
            if (boneX >= 0f) {
                lightningStrikes.add(new LightningStrike(null, boneX, boneY,
                        now + 180L + strikeIndex++ * 95L, random.nextFloat() * 10000f, 1));
            }
            if (mouseX >= 0f) {
                lightningStrikes.add(new LightningStrike(null, mouseX, mouseY,
                        now + 180L + strikeIndex * 95L, random.nextFloat() * 10000f, 2));
            }
            addPopup(playerX, playerY - .06f, "LIGHTNING STRIKE!", Color.rgb(120, 220, 255));
        } else if (type == POWER_INFERNO) {
            infernoUntil = now + INFERNO_DURATION_MS;
            nextInfernoShotAt = now;
            infernoShots.clear();
            addPopup(playerX, playerY - .06f, "INFERNO!", Color.rgb(255, 135, 45));
            triggerShake(now, .38f);
        }
        if (type == POWER_LIGHTNING) playSound(PRIO_OVER, SND_LIGHTNING);
        else if (type == POWER_INFERNO) playSound(PRIO_OVER, SND_INFERNO);
        else playSound(PRIO_FIRE, SND_FIRE);
    }

    private boolean handleWeaponStorageTouch(float x, float y, int w, int h, long now) {
        int count = countAvailableWeaponTypes();
        if (count == 0) return false;
        int[] types = {POWER_PAW_BOMB, POWER_LIGHTNING, POWER_MISSILES, POWER_INFERNO};
        float cardW = Math.min(w * .105f, h * .105f);
        float cardH = h * .064f;
        float gap = w * .012f;
        float totalW = count * cardW + (count - 1) * gap;
        float leftX = (w - totalW) * .5f;
        int slot = 0;
        for (int type : types) {
            if (getStoredWeaponCount(type) <= 0) continue;
            float leftEdge = leftX + slot * (cardW + gap);
            float top = h * .925f;
            if (x >= leftEdge - w * .008f && x <= leftEdge + cardW + w * .008f
                    && y >= top - h * .012f && y <= top + cardH + h * .012f) {
                removeStoredWeapon(type);
                selectedWeaponType = -1;
                fireStoredWeapon(type, now);
                return true;
            }
            slot++;
        }
        return false;
    }

    private void drawWeaponStorageHud(Canvas c, int w, int h, long now) {
        Typeface oldTypeface = p.getTypeface();
        Paint.Align oldAlign = p.getTextAlign();
        int count = countAvailableWeaponTypes();
        if (count == 0) return;
        int[] types = {POWER_PAW_BOMB, POWER_LIGHTNING, POWER_MISSILES, POWER_INFERNO};
        float cardW = Math.min(w * .105f, h * .105f);
        float cardH = h * .064f;
        float gap = w * .012f;
        float totalW = count * cardW + (count - 1) * gap;
        float leftX = (w - totalW) * .5f;
        int slot = 0;
        for (int type : types) {
            int amount = getStoredWeaponCount(type);
            if (amount <= 0) continue;
            float x = leftX + slot * (cardW + gap);
            float top = h * .925f;
            p.setColor(withAlpha(navy, 220));
            c.drawRoundRect(x, top, x + cardW, top + cardH, 8f, 8f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(selectedWeaponType == type ? 3f : 1.5f);
            p.setColor(selectedWeaponType == type ? gold : Color.rgb(75, 125, 180));
            c.drawRoundRect(x, top, x + cardW, top + cardH, 8f, 8f, p);
            p.setStyle(Paint.Style.FILL);
            float iconR = Math.min(w, h) * .014f;
            drawTouchCollectableIcon(c, type, x + cardW * .34f, top + cardH * .48f, iconR, now);
            p.setTypeface(condensedBold);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.max(13f, h * .023f));
            p.setColor(gold);
            c.drawText("x" + amount, x + cardW * .72f, top + cardH * .60f, p);
            slot++;
        }
        p.setTypeface(oldTypeface);
        p.setTextAlign(oldAlign);
    }

    private void drawWeaponSelectionOverlay(Canvas c, int w, int h) {
        Typeface oldTypeface = p.getTypeface();
        Paint.Align oldAlign = p.getTextAlign();
        p.setColor(0xE8071226);
        c.drawRect(0, 0, w, h, p);
        float cx = w * .5f, cy = h * .5f;
        float panelW = w * .43f, panelH = h * .285f;
        p.setColor(Color.rgb(7, 19, 38));
        c.drawRoundRect(cx - panelW, cy - panelH, cx + panelW, cy + panelH, 20f, 20f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        p.setColor(gold);
        c.drawRoundRect(cx - panelW, cy - panelH, cx + panelW, cy + panelH, 20f, 20f, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(condensedBold);
        p.setColor(gold);
        p.setTextSize(Math.max(26f, h * .052f));
        c.drawText("WEAPON SELECT", cx, cy - h * .185f, p);
        p.setColor(Color.rgb(165, 205, 245));
        p.setTextSize(Math.max(14f, h * .023f));
        c.drawText("GAME PAUSED", cx, cy - h * .125f, p);

        int available = countAvailableWeaponTypes();
        float cardW = w * .205f, cardH = h * .155f;
        float gap = w * .025f;
        float total = available * cardW + Math.max(0, available - 1) * gap;
        float start = cx - total * .5f;
        for (int i = 0; i < available; i++) {
            int type = weaponTypeAtAvailableIndex(i);
            float x = start + i * (cardW + gap);
            float top = cy - cardH * .30f;
            boolean active = i == weaponSelectIndex;
            p.setColor(active ? Color.rgb(27, 49, 76) : Color.rgb(17, 36, 61));
            c.drawRoundRect(x, top, x + cardW, top + cardH, 14f, 14f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(active ? 4f : 2f);
            p.setColor(active ? gold : Color.rgb(65, 105, 155));
            c.drawRoundRect(x, top, x + cardW, top + cardH, 14f, 14f, p);
            p.setStyle(Paint.Style.FILL);
            drawTouchCollectableIcon(c, type, x + cardW * .27f, top + cardH * .50f,
                    Math.min(w, h) * .048f, SystemClock.uptimeMillis());
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(white);
            p.setTextSize(Math.max(15f, h * .026f));
            c.drawText(weaponName(type), x + cardW * .70f, top + cardH * .47f, p);
            p.setColor(gold);
            p.setTextSize(Math.max(16f, h * .029f));
            c.drawText("x" + getStoredWeaponCount(type), x + cardW * .70f, top + cardH * .72f, p);
            if (active) {
                p.setColor(mint);
                p.setTextSize(Math.max(13f, h * .021f));
                c.drawText("SELECTED", x + cardW * .70f, top - h * .012f, p);
            }
        }
        p.setColor(mint);
        p.setTextSize(Math.max(13f, h * .022f));
        c.drawText("LEFT / RIGHT TO CHOOSE     OK TO CONFIRM", cx, cy + h * .205f, p);
        p.setColor(white);
        p.setTextSize(Math.max(11f, h * .019f));
        c.drawText("BACK TO CANCEL", cx, cy + h * .245f, p);
        p.setTypeface(oldTypeface);
        p.setTextAlign(oldAlign);
    }

    private void drawPawBomb(Canvas c, PawBomb bomb, int w, int h, long now) {
        Typeface oldTypeface = p.getTypeface();
        Paint.Align oldAlign = p.getTextAlign();
        float x = bomb.x * w, y = bomb.y * h;
        float r = Math.min(w, h) * .020f;
        float pulse = 1f + .12f * (float)Math.sin(now * .018f);
        p.setColor(withAlpha(coral, 65));
        c.drawCircle(x, y, r * 1.8f * pulse, p);
        p.setColor(Color.rgb(42, 49, 70));
        c.drawCircle(x, y, r, p);
        p.setColor(coral);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, r * .18f));
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(gold);
        c.drawCircle(x + r * .55f, y - r * .65f, r * .23f, p);
        if (bomb.armed) {
            long leftMs = Math.max(0L, bomb.detonatesAt - now);
            p.setTypeface(condensedBold);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.max(14f, r * 1.35f));
            p.setColor(white);
            c.drawText(String.valueOf((leftMs + 999L) / 1000L), x, y - r * 1.55f, p);
            p.setTextAlign(Paint.Align.LEFT);
        }
        p.setTypeface(oldTypeface);
        p.setTextAlign(oldAlign);
    }

    private void drawLightningStrike(Canvas c, LightningStrike strike, int w, int h, long now) {
        long elapsed = now - (strike.impactAt - 180L);
        float progress = Math.max(0f, Math.min(1f, elapsed / 180f));
        float endX = strike.targetX * w, endY = strike.targetY * h;
        float visibleY = h * .025f + (endY - h * .025f) * progress;
        float startX = endX + (float)Math.sin(strike.seed) * w * .12f;
        Path bolt = new Path();
        bolt.moveTo(startX, h * .015f);
        int segments = 7;
        for (int i = 1; i < segments; i++) {
            float t = i / (float)segments;
            float jitter = (float)Math.sin(strike.seed + i * 8.17f) * w * .018f;
            bolt.lineTo(startX + (endX - startX) * t + jitter, h * .015f + (visibleY - h * .015f) * t);
        }
        bolt.lineTo(endX, visibleY);
        int alpha = strike.resolved ? Math.max(0, 255 - (int)((now - strike.impactAt) * .72f)) : 255;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(9f, Math.min(w, h) * .014f));
        p.setColor(withAlpha(Color.rgb(45, 170, 255), alpha / 3));
        c.drawPath(bolt, p);
        p.setStrokeWidth(Math.max(4f, Math.min(w, h) * .006f));
        p.setColor(withAlpha(Color.rgb(100, 220, 255), alpha));
        c.drawPath(bolt, p);
        p.setStrokeWidth(Math.max(1.8f, Math.min(w, h) * .0025f));
        p.setColor(withAlpha(white, alpha));
        c.drawPath(bolt, p);
        // Two short forks make each strike visibly branched.
        for (int fork = 0; fork < 4; fork++) {
            float branchT = .22f + fork * .17f;
            float fx = startX + (endX - startX) * branchT;
            float fy = h * .015f + (visibleY - h * .015f) * branchT;
            Path branch = new Path();
            branch.moveTo(fx, fy);
            float direction = (fork % 2 == 0) ? -1f : 1f;
            branch.lineTo(fx + direction * w * .045f, fy + h * .055f);
            branch.lineTo(fx + direction * w * .065f, fy + h * .09f);
            p.setStrokeWidth(Math.max(2f, Math.min(w, h) * .0035f));
            p.setColor(withAlpha(Color.rgb(115, 225, 255), alpha));
            c.drawPath(branch, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
        if (strike.resolved) {
            p.setColor(withAlpha(white, alpha));
            c.drawCircle(endX, endY, Math.min(w, h) * .025f, p);
        }
    }

    private void drawPowerDrop(Canvas c, PowerDrop pd, int w, int h, long now) {
        float x = pd.x * w, y = pd.y * h;
        float r = Math.min(w, h) * .022f;
        float sway = (float) Math.sin(now * 0.006f + pd.seed) * 6f;
        c.save();
        c.rotate(sway, x, y);
        // Every falling power-up uses the same icon radius as Freeze.
        float iconRadius = r * 1.18f;
        drawTouchCollectableIcon(c, pd.type, x, y, iconRadius, now);
        c.restore();
    }

    private void drawTouchCollectableIcon(Canvas c, int type, float x, float y, float r, long now) {
        if (type != -2 && type != -3) r *= 1.5f;
        float pulse = 1f + .035f * (float) Math.sin(now * .0045f);
        int electricBlue = Color.rgb(70, 175, 255);
        int paleBlue = Color.rgb(165, 225, 255);
        int violet = Color.rgb(145, 105, 255);

        if (type == -1) {
            drawBoneCollectable(c, x, y, r, now);
        } else if (type == -2 || type == -3) {
            int count = type == -3 ? 2 : 1;
            for (int i = 0; i < count; i++) {
                float ox = count == 2 ? (i == 0 ? -r * .55f : r * .55f) : 0f;
                p.setColor(catBlack);
                c.drawCircle(x + ox, y + r * .08f, r * .55f, p);
                drawTriangle(c, x + ox - r * .48f, y - r * .15f, x + ox - r * .24f, y - r * .82f, x + ox - r * .04f, y - r * .28f);
                drawTriangle(c, x + ox + r * .04f, y - r * .28f, x + ox + r * .24f, y - r * .82f, x + ox + r * .48f, y - r * .15f);
                p.setColor(catWhite);
                c.drawCircle(x + ox, y + r * .28f, r * .25f, p);
            }
        } else if (type == -4) {
            drawMegaPowerCollectable(c, x, y, r, now);
        } else if (type == -5) {
            drawRapidPawCollectable(c, x, y, r, now);
        } else if (type == -6) {
            drawShieldCollectableIcon(c, x, y, r, Color.rgb(65, 165, 255), now);
        } else if (type == -7) {
            float breathe = 1f + .045f * (float) Math.sin(now * .004f);
            drawEnergyAura(c, x, y, r * 1.18f, electricBlue, 52);
            drawEnergyRing(c, x, y, r, electricBlue, now, .85f);
            c.save();
            c.rotate((float) (now * .025f), x, y);
            c.scale(breathe, breathe, x, y);
            p.setColor(Color.rgb(65, 145, 220));
            c.drawCircle(x, y, r * .68f, p);
            p.setColor(Color.rgb(115, 190, 250));
            c.drawCircle(x, y, r * .57f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(2f, r * .105f));
            p.setColor(white);
            c.drawArc(x - r * .55f, y - r * .45f, x + r * .35f, y + r * .45f, -40f, 165f, false, p);
            c.drawArc(x - r * .30f, y - r * .55f, x + r * .55f, y + r * .35f, 110f, 165f, false, p);
            c.drawArc(x - r * .45f, y - r * .30f, x + r * .45f, y + r * .55f, 205f, 145f, false, p);
            p.setStyle(Paint.Style.FILL);
            c.restore();
        } else if (type == POWER_MISSILES) {
            float flicker = .75f + .25f * (float) Math.sin(now * .018f);
            drawEnergyAura(c, x, y, r * 1.15f, electricBlue, 36);
            drawEnergyRing(c, x, y, r, electricBlue, now, .78f);
            p.setColor(withAlpha(Color.rgb(255, 145, 45), (int) (175 * flicker)));
            drawTriangle(c, x - r * .22f, y + r * .42f, x + r * .22f, y + r * .42f,
                    x + r * .02f, y + r * (1.02f + flicker * .10f));
            p.setColor(gold);
            drawTriangle(c, x - r * .12f, y + r * .43f, x + r * .12f, y + r * .43f,
                    x, y + r * .82f);
            p.setColor(navy);
            c.drawRoundRect(x - r * .25f, y - r * .43f, x + r * .25f, y + r * .57f,
                    r * .16f, r * .16f, p);
            p.setColor(white);
            c.drawRoundRect(x - r * .18f, y - r * .42f, x + r * .18f, y + r * .53f,
                    r * .13f, r * .13f, p);
            p.setColor(coral);
            drawTriangle(c, x - r * .31f, y - r * .34f, x + r * .31f, y - r * .34f,
                    x, y - r * .94f);
            p.setColor(Color.rgb(255, 205, 195));
            c.drawCircle(x, y - r * .42f, r * .07f, p);
        } else if (type == POWER_TRIPLE) {
            drawTriplePawsCollectable(c, x, y, r, now);
        } else if (type == POWER_PAW_BOMB) {
            float fuse = .75f + .25f * (float) Math.sin(now * .006f + .8f);
            drawEnergyAura(c, x, y, r * 1.12f, coral, 38);
            drawEnergyRing(c, x, y, r, gold, now, .72f);
            p.setColor(navy);
            c.drawCircle(x, y + r * .12f, r * .62f, p);
            p.setColor(Color.rgb(45, 50, 67));
            c.drawCircle(x - r * .10f, y + r * .02f, r * .47f, p);
            p.setColor(withAlpha(white, 170));
            c.drawOval(x - r * .36f, y - r * .32f, x - r * .05f, y + r * .18f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, r * .10f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(gold);
            c.drawLine(x + r * .23f, y - r * .39f, x + r * .47f, y - r * .69f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(Color.rgb(255, 190, 65), (int) (230 * fuse)));
            c.drawCircle(x + r * .49f, y - r * .72f, r * (.12f + .035f * fuse), p);
            p.setColor(white);
            c.drawCircle(x + r * .49f, y - r * .72f, r * .045f, p);
        } else if (type == POWER_FREEZE) {
            drawEnergyAura(c, x, y, r * 1.20f, paleBlue, 55);
            drawEnergyRing(c, x, y, r, paleBlue, now, .72f);
            c.save();
            c.rotate(now * .018f, x, y);
            collectablePath.reset();
            for (int arm = 0; arm < 6; arm++) {
                double a = arm * Math.PI / 3.0 - Math.PI / 2.0;
                float ex = x + (float) Math.cos(a) * r * .78f;
                float ey = y + (float) Math.sin(a) * r * .78f;
                if (arm == 0) collectablePath.moveTo(x, y);
                collectablePath.lineTo(ex, ey);
                float bx = x + (float) Math.cos(a) * r * .48f;
                float by = y + (float) Math.sin(a) * r * .48f;
                float leftA = (float) (a + Math.PI * .82);
                float rightA = (float) (a - Math.PI * .82);
                collectablePath.moveTo(bx, by);
                collectablePath.lineTo(bx + (float) Math.cos(leftA) * r * .20f,
                        by + (float) Math.sin(leftA) * r * .20f);
                collectablePath.moveTo(bx, by);
                collectablePath.lineTo(bx + (float) Math.cos(rightA) * r * .20f,
                        by + (float) Math.sin(rightA) * r * .20f);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Math.max(2.2f, r * .13f));
            p.setColor(Color.rgb(100, 195, 255));
            c.drawPath(collectablePath, p);
            p.setStrokeWidth(Math.max(1.2f, r * .055f));
            p.setColor(white);
            c.drawPath(collectablePath, p);
            p.setStyle(Paint.Style.FILL);
            c.restore();
        } else if (type == POWER_MAGNET) {
            drawEnergyAura(c, x, y, r * 1.16f, coral, 42);
            drawEnergyRing(c, x, y, r, electricBlue, now, .78f);
            float armX = r * .46f;
            float topY = y - r * .62f;
            float arcTopY = y - r * .12f;
            float botY = y + r * .62f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(5f, r * .29f));
            p.setColor(navy);
            c.drawArc(x - armX, arcTopY, x + armX, botY, 0f, 180f, false, p);
            c.drawLine(x - armX, topY + r * .24f, x - armX, arcTopY + r * .04f, p);
            c.drawLine(x + armX, topY + r * .24f, x + armX, arcTopY + r * .04f, p);
            p.setStrokeWidth(Math.max(3.5f, r * .20f));
            p.setColor(coral);
            c.drawArc(x - armX, arcTopY, x + armX, botY, 0f, 180f, false, p);
            c.drawLine(x - armX, topY + r * .24f, x - armX, arcTopY + r * .04f, p);
            c.drawLine(x + armX, topY + r * .24f, x + armX, arcTopY + r * .04f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(white);
            c.drawRoundRect(x - armX - r * .13f, topY - r * .02f,
                    x - armX + r * .13f, topY + r * .31f, r * .05f, r * .05f, p);
            c.drawRoundRect(x + armX - r * .13f, topY - r * .02f,
                    x + armX + r * .13f, topY + r * .31f, r * .05f, r * .05f, p);
            p.setColor(withAlpha(gold, 180));
            c.drawCircle(x, y + r * .72f, r * .09f * pulse, p);
        } else if (type == POWER_GOLD_SHIELD) {
            drawShieldCollectableIcon(c, x, y, r, Color.rgb(255, 198, 45), now);
        } else if (type == POWER_LIGHTNING) {
            drawLightningCollectable(c, x, y, r, now);
        } else if (type == POWER_MEGA_LASER) {
            drawMegaLaserCollectable(c, x, y, r, now);
        } else if (type == POWER_GOLDEN_FISH) {
            float wag = (float) Math.sin(now * .010f) * r * .22f;
            float tilt = (float) Math.sin(now * .006f) * 5f;
            drawEnergyAura(c, x, y, r * 1.16f, gold, 48);
            drawEnergyRing(c, x, y, r, gold, now, .72f);
            c.save();
            c.rotate(tilt, x, y);
            p.setColor(navy);
            c.drawOval(x - r * .68f, y - r * .38f, x + r * .43f, y + r * .38f, p);
            p.setColor(gold);
            c.drawOval(x - r * .62f, y - r * .33f, x + r * .38f, y + r * .33f, p);
            drawTriangle(c, x + r * .22f, y,
                    x + r * .78f, y - r * .40f + wag,
                    x + r * .78f, y + r * .40f + wag);
            p.setColor(Color.rgb(255, 225, 125));
            drawTriangle(c, x - r * .20f, y - r * .28f,
                    x + r * .06f, y - r * .56f,
                    x + r * .12f, y - r * .25f);
            p.setColor(white);
            c.drawCircle(x - r * .36f, y - r * .08f, r * .12f, p);
            p.setColor(navy);
            c.drawCircle(x - r * .38f, y - r * .08f, r * .06f, p);
            c.restore();
        } else if (type == POWER_SCORE_FRENZY) {
            // Deliberately only a stronger size pulse: no glow, sparkles or sweep.
            float zoom = 1f + .19f * (float) Math.sin(now * .0027f);
            c.save();
            c.scale(zoom, zoom, x, y);
            p.setColor(gold);
            p.setTypeface(condensedBold);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.max(10f, r * .98f));
            c.drawText("2X", x, y + r * .34f, p);
            p.setTextAlign(Paint.Align.LEFT);
            c.restore();
        } else if (type == POWER_INFERNO) {
            // Keep the established flame artwork; the slowed clock makes its flicker readable.
            drawInfernoFlameIcon(c, x, y, r, (long) (now * .2f));
        }
    }

    private void drawEnergyAura(Canvas c, float x, float y, float r, int colour, int alpha) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(colour, alpha));
        c.drawCircle(x, y, r, p);
        p.setColor(withAlpha(colour, alpha / 2));
        c.drawCircle(x, y, r * .72f, p);
    }

    private void drawEnergyRing(Canvas c, float x, float y, float r, int colour, long now, float strength) {
        float pulse = 1f + .035f * (float) Math.sin(now * .0042f);
        float ringR = r * .98f * pulse;
        float sweep = (now * .075f) % 360f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1.8f, r * .075f));
        p.setColor(withAlpha(colour, (int) (145 * strength)));
        c.drawCircle(x, y, ringR, p);
        p.setStrokeWidth(Math.max(1.1f, r * .04f));
        p.setColor(withAlpha(white, (int) (175 * strength)));
        c.drawArc(x - ringR, y - ringR, x + ringR, y + ringR,
                sweep, 78f, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawBoneCollectable(Canvas c, float x, float y, float r, long now) {
        float bob = (float) Math.sin(now * .004f) * r * .035f;
        float rock = (float) Math.sin(now * .003f) * 5f;
        drawEnergyAura(c, x, y, r * 1.10f, gold, 44);
        drawEnergyRing(c, x, y, r, gold, now, .76f);
        c.save();
        c.rotate(rock, x, y + bob);
        float cy = y + bob;
        p.setColor(navy);
        c.drawRoundRect(x - r * .82f, cy - r * .19f, x + r * .82f, cy + r * .19f,
                r * .17f, r * .17f, p);
        for (int side = -1; side <= 1; side += 2) {
            float bx = x + side * r * .80f;
            c.drawCircle(bx, cy - r * .22f, r * .25f, p);
            c.drawCircle(bx, cy + r * .22f, r * .25f, p);
        }
        p.setColor(gold);
        c.drawRoundRect(x - r * .78f, cy - r * .15f, x + r * .78f, cy + r * .15f,
                r * .13f, r * .13f, p);
        for (int side = -1; side <= 1; side += 2) {
            float bx = x + side * r * .77f;
            c.drawCircle(bx, cy - r * .19f, r * .21f, p);
            c.drawCircle(bx, cy + r * .19f, r * .21f, p);
        }
        p.setColor(Color.rgb(255, 250, 230));
        c.drawRoundRect(x - r * .73f, cy - r * .105f, x + r * .73f, cy + r * .105f,
                r * .10f, r * .10f, p);
        for (int side = -1; side <= 1; side += 2) {
            float bx = x + side * r * .74f;
            c.drawCircle(bx, cy - r * .17f, r * .17f, p);
            c.drawCircle(bx, cy + r * .17f, r * .17f, p);
        }
        c.restore();
    }

    private void drawPawPrint(Canvas c, float x, float y, float r, int colour, float angle) {
        p.setStyle(Paint.Style.FILL);
        c.save();
        c.rotate(angle, x, y);
        p.setColor(navy);
        c.drawCircle(x, y + r * .16f, r * .40f, p);
        c.drawCircle(x - r * .39f, y - r * .25f, r * .20f, p);
        c.drawCircle(x - r * .13f, y - r * .48f, r * .20f, p);
        c.drawCircle(x + r * .17f, y - r * .48f, r * .20f, p);
        c.drawCircle(x + r * .43f, y - r * .22f, r * .19f, p);
        p.setColor(colour);
        c.drawCircle(x, y + r * .13f, r * .34f, p);
        c.drawCircle(x - r * .39f, y - r * .25f, r * .145f, p);
        c.drawCircle(x - r * .13f, y - r * .48f, r * .145f, p);
        c.drawCircle(x + r * .17f, y - r * .48f, r * .145f, p);
        c.drawCircle(x + r * .43f, y - r * .22f, r * .14f, p);
        p.setColor(withAlpha(white, 175));
        c.drawCircle(x - r * .10f, y + r * .02f, r * .075f, p);
        c.restore();
    }

    private void drawRapidPawCollectable(Canvas c, float x, float y, float r, long now) {
        drawEnergyAura(c, x, y, r * 1.12f, Color.rgb(100, 185, 255), 42);
        drawEnergyRing(c, x, y, r, Color.rgb(100, 185, 255), now, .70f);
        float bob = (float) Math.sin(now * .004f) * r * .035f;
        drawPawPrint(c, x, y + bob, r * .82f, white, -4f);
    }

    private void drawTriplePawsCollectable(Canvas c, float x, float y, float r, long now) {
        drawEnergyAura(c, x, y, r * 1.10f, Color.rgb(110, 180, 255), 35);
        drawEnergyRing(c, x, y, r, Color.rgb(110, 180, 255), now, .46f);
        float drift = (float) Math.sin(now * .0045f) * r * .035f;
        drawPawPrint(c, x - r * .43f, y + r * .20f + drift, r * .48f, mint, -12f);
        drawPawPrint(c, x + r * .43f, y + r * .20f - drift, r * .48f, coral, 12f);
        drawPawPrint(c, x, y - r * .34f, r * .50f, gold, 0f);
    }

    private void drawMegaPowerCollectable(Canvas c, float x, float y, float r, long now) {
        drawEnergyAura(c, x, y, r * 1.15f, gold, 43);
        drawEnergyRing(c, x, y, r, gold, now, .76f);
        collectablePath.reset();
        collectablePath.moveTo(x - r * .70f, y - r * .55f);
        collectablePath.lineTo(x, y - r * .78f);
        collectablePath.lineTo(x + r * .70f, y - r * .55f);
        collectablePath.lineTo(x + r * .58f, y + r * .14f);
        collectablePath.lineTo(x, y + r * .78f);
        collectablePath.lineTo(x - r * .58f, y + r * .14f);
        collectablePath.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(navy);
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(3f, r * .15f));
        p.setColor(gold);
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(Color.rgb(60, 100, 150), 110));
        c.drawLine(x - r * .43f, y - r * .35f, x + r * .43f, y - r * .35f, p);
        float wag = (float) Math.sin(now * .006f) * 5f;
        drawPawPrint(c, x - r * .27f, y + r * .03f, r * .38f, mint, -wag);
        drawPawPrint(c, x + r * .27f, y + r * .03f, r * .38f, gold, wag);
    }

    private void drawShieldCollectableIcon(Canvas c, float x, float y, float r, int colour, long now) {
        boolean goldShield = colour == Color.rgb(255, 198, 45);
        int ringColour = goldShield ? gold : Color.rgb(70, 175, 255);
        drawEnergyAura(c, x, y, r * 1.12f, ringColour, 38);
        drawEnergyRing(c, x, y, r, goldShield ? white : ringColour, now, .72f);
        collectablePath.reset();
        collectablePath.moveTo(x - r * .72f, y - r * .62f);
        collectablePath.lineTo(x, y - r * .82f);
        collectablePath.lineTo(x + r * .72f, y - r * .62f);
        collectablePath.lineTo(x + r * .62f, y + r * .15f);
        collectablePath.lineTo(x, y + r * .80f);
        collectablePath.lineTo(x - r * .62f, y + r * .15f);
        collectablePath.close();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(3f, r * .15f));
        p.setColor(navy);
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(navy, 245));
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, r * .085f));
        p.setColor(colour);
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(goldShield ? white : mint);
        c.drawLine(x, y - r * .54f, x, y + r * .45f, p);
    }

    private void drawLightningCollectable(Canvas c, float x, float y, float r, long now) {
        float jitterX = (float) Math.sin(now * .014f) * r * .025f;
        float jitterY = (float) Math.cos(now * .012f) * r * .018f;
        int electricBlue = Color.rgb(70, 180, 255);
        drawEnergyAura(c, x, y, r * 1.02f, electricBlue, 58);
        drawEnergyRing(c, x, y, r, electricBlue, now, .82f);
        // Subdued diagonal energy rays sit behind the main bolt.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1.5f, r * .045f));
        p.setColor(withAlpha(electricBlue, 75));
        c.drawLine(x - r * .72f, y - r * .70f, x - r * .42f, y - r * .40f, p);
        c.drawLine(x + r * .72f, y + r * .70f, x + r * .42f, y + r * .40f, p);
        p.setStyle(Paint.Style.FILL);
        collectablePath.reset();
        collectablePath.moveTo(x + jitterX + r * .20f, y + jitterY - r * .88f);
        collectablePath.lineTo(x + jitterX - r * .43f, y + jitterY + r * .02f);
        collectablePath.lineTo(x + jitterX - r * .06f, y + jitterY + r * .02f);
        collectablePath.lineTo(x + jitterX - r * .24f, y + jitterY + r * .88f);
        collectablePath.lineTo(x + jitterX + r * .46f, y + jitterY - r * .13f);
        collectablePath.lineTo(x + jitterX + r * .09f, y + jitterY - r * .13f);
        collectablePath.close();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(3f, r * .13f));
        p.setColor(navy);
        c.drawPath(collectablePath, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(electricBlue);
        c.drawPath(collectablePath, p);
        p.setColor(white);
        c.save();
        c.scale(.55f, .88f, x, y);
        c.drawPath(collectablePath, p);
        c.restore();
        p.setColor(white);
        c.drawCircle(x, y - r * .88f, r * .12f, p);
        p.setColor(gold);
        c.drawCircle(x, y + r * .83f, r * .10f, p);
    }

    private void drawMegaLaserCollectable(Canvas c, float x, float y, float r, long now) {
        int electricBlue = Color.rgb(45, 155, 255);
        float ringY = y + (float) Math.sin(now * .004f) * r * .52f;
        drawEnergyAura(c, x, y, r * 1.02f, electricBlue, 62);
        drawEnergyRing(c, x, y, r, electricBlue, now, .88f);
        // Narrow crossed rays remain secondary to the central beam.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1.4f, r * .04f));
        p.setColor(withAlpha(Color.rgb(125, 220, 255), 70));
        c.drawLine(x - r * .72f, y - r * .58f, x - r * .46f, y - r * .32f, p);
        c.drawLine(x + r * .72f, y + r * .58f, x + r * .46f, y + r * .32f, p);
        c.drawLine(x + r * .64f, y - r * .66f, x + r * .43f, y - r * .45f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(gold);
        c.drawRoundRect(x - r * .34f, y + r * .48f, x + r * .34f, y + r * .78f,
                r * .12f, r * .12f, p);
        p.setColor(Color.rgb(255, 225, 150));
        c.drawRoundRect(x - r * .25f, y + r * .50f, x + r * .25f, y + r * .70f,
                r * .08f, r * .08f, p);
        p.setColor(withAlpha(electricBlue, 175));
        c.drawRoundRect(x - r * .23f, y - r * .76f, x + r * .23f, y + r * .53f,
                r * .12f, r * .12f, p);
        p.setColor(electricBlue);
        c.drawRoundRect(x - r * .14f, y - r * .76f, x + r * .14f, y + r * .53f,
                r * .08f, r * .08f, p);
        p.setColor(white);
        c.drawRoundRect(x - r * .055f, y - r * .76f, x + r * .055f, y + r * .53f,
                r * .04f, r * .04f, p);
        p.setColor(white);
        c.drawCircle(x, y - r * .78f, r * .16f, p);
        p.setColor(paleLaserBlue());
        c.drawCircle(x, y - r * .78f, r * .09f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, r * .065f));
        p.setColor(white);
        c.drawOval(x - r * .78f, ringY - r * .13f, x + r * .78f, ringY + r * .13f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private int paleLaserBlue() {
        return Color.rgb(175, 235, 255);
    }

    private void drawInfernoFlameIcon(Canvas c, float x, float y, float r, long now) {
        float flickerA = (float) Math.sin(now * .043f);
        float flickerB = (float) Math.sin(now * .067f + 1.7f);
        float leftShift = flickerA * r * .12f;
        float tipShift = flickerB * r * .15f;
        Path flame = new Path();
        flame.moveTo(x, y + r * .86f);
        flame.cubicTo(x - r * (1.00f + flickerA * .07f), y + r * .18f,
                x - r * .16f + leftShift, y - r * .18f,
                x - r * .10f + tipShift, y - r * .94f);
        flame.cubicTo(x + r * (1.00f - flickerB * .06f), y - r * .04f,
                x + r * .72f + leftShift, y + r * .55f,
                x, y + r * .86f);
        flame.close();
        p.setColor(Color.rgb(245, 55, 25));
        c.drawPath(flame, p);
        Path inner = new Path();
        inner.moveTo(x, y + r * .62f);
        inner.cubicTo(x - r * .42f, y + r * .12f,
                x + r * (.08f + flickerA * .05f), y - r * .10f,
                x + r * (.10f + flickerB * .07f), y - r * (.57f + flickerA * .04f));
        inner.cubicTo(x + r * .58f, y + r * .08f,
                x + r * .40f, y + r * .42f,
                x, y + r * .62f);
        inner.close();
        p.setColor(Color.rgb(255, 220, 65));
        c.drawPath(inner, p);
        p.setColor(white);
        c.drawCircle(x + flickerA * r * .04f, y + r * .28f, r * .15f, p);
    }

    // ------------------------------------------------------------------ models

    private static final class ScoreEntry {
        final String initials;
        final int score;
        final String difficulty;

        ScoreEntry(String initials, int score, String difficulty) {
            this.initials = initials;
            this.score = score;
            this.difficulty = difficulty;
        }
    }

    private static final class Enemy {
        float x, y, baseX, baseY, homeX, homeY, rowDir, diveOriginX, diveOriginY, divePhase, trailX, trailY;
        float diveDirection = 1f;
        float diveBounceX, diveBounceY;
        boolean diveBounced;
        final int row, col;
        int maxHp, hp, diveStyle, bossType, specialType;
        int bossShieldHp, maxShieldHp;
        final boolean isBoss;
        boolean diving, canTeleport;
        boolean gravityFalling, phantomDying, phantomDissolveSpawned;
        boolean destroyAfterBarrierHit, bossBeamCharging;
        long flashUntil, nextBossFireAt, nextTeleportAt, nextReinforceAt;
        long gravityHitAt, gravityLastSparkAt, phantomCycleAt, phantomDeathAt;
        float gravitySpeed, gravityStartX, gravityStartY, gravityWobblePhase;
        long phantomLastSmokeAt;
        long nextBossBeamAt, bossBeamChargeAt, bossBeamUntil, lastBossFireAt;
        long bossAttackNextAt;
        int bossAttackMode, bossAttackShotsLeft, bossAttackIndex, bossAttackSequence;
        int bulldogMissilesLeft, bulldogTurretIndex, bulldogVolleySequence;
        long bulldogNextMissileAt;
        float bossBeamX;
        long rottweilerSlamStartAt;
        int rottweilerSlamCycle = -1;
        float teleportMinX, teleportMaxX;
        float bossTeleportFromX, bossTeleportToX;
        int bossTeleportPhase;
        long nextBossTeleportAt, bossTeleportPhaseAt;

        Enemy(float x, float y, int row, int col, int hp, boolean isBoss) {
            this.x = x; this.y = y; this.baseX = x; this.baseY = y;
            this.homeX = x; this.homeY = y;
            this.trailX = x; this.trailY = y;
            this.row = row; this.col = col; this.hp = hp; this.maxHp = hp; this.isBoss = isBoss;
        }
    }

    private static final class EnemyParticle {
        float x, y, vx, vy, life, maxLife, size;
        final int colour;
        EnemyParticle(float x, float y, float vx, float vy, float life, float size, int colour) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.life = life; this.maxLife = life; this.size = size; this.colour = colour;
        }
    }

    private static final class InfernoShot {
        float x, y;
        final float vx, vy;
        final long seedOffset;
        InfernoShot(float x, float y, float vx, float vy) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.seedOffset = (long) (Math.random() * 10000L);
        }
    }

    private static final class Shot {
        float x, y, vx, v, targetX, targetY;
        int missileStage, playerKind, pairId;
        long lastTrailAt;
        boolean ricocheted, pawVisual;
        Enemy lastHitEnemy;

        Shot(float x, float y, float v) { this.x = x; this.y = y; this.v = v; }

        static Shot playerPaired(float x, float y, float v, int pairId) {
            Shot s = new Shot(x, y, v);
            s.pairId = pairId;
            return s;
        }

        static Shot bossMissile(float x, float y, float vx, float vy, int stage) {
            Shot s = new Shot(x, y, vy);
            s.vx = vx;
            s.missileStage = stage;
            return s;
        }

        static Shot bossAttackShot(float x, float y, float vx, float vy, boolean missile,
                                   float targetX, float targetY) {
            Shot s = new Shot(x, y, vy);
            s.vx = vx;
            s.missileStage = missile ? 7 : 6;
            s.targetX = targetX;
            s.targetY = targetY;
            return s;
        }
    }

    private static final class Shield {
        final float x, y, width = .11f, height = .045f;
        int hp = 4;
        Shield(float x, float y) { this.x = x; this.y = y; }
    }

    private static final class Blast {
        final float x, y;
        final int colour;
        final boolean big;
        final long startedAt;
        final float seedAngle;
        final boolean shockwave;
        final boolean flashOnly;

        Blast(float x, float y, int colour, boolean big, long startedAt, float seedAngle, boolean shockwave) {
            this(x, y, colour, big, startedAt, seedAngle, shockwave, false);
        }

        Blast(float x, float y, int colour, boolean big, long startedAt, float seedAngle,
              boolean shockwave, boolean flashOnly) {
            this.x = x; this.y = y; this.colour = colour; this.big = big;
            this.startedAt = startedAt; this.seedAngle = seedAngle;
            this.shockwave = shockwave; this.flashOnly = flashOnly;
        }
    }

    private static final class BoneDrop {
        float x, y, vy;
        final int points;
        final float seed;
        BoneDrop(float x, float y, int points) {
            this.x = x; this.y = y; this.points = points;
            this.vy = 0.00018f;
            this.seed = (float) (Math.random() * Math.PI * 2.0);
        }
    }

    private static final class ShieldDrop {
        float x, y;
        final float vy = 0.00016f;
        final float seed;
        ShieldDrop(float x, float y) {
            this.x = x; this.y = y;
            this.seed = (float) (Math.random() * Math.PI * 2.0);
        }
    }

    private static final class ParachuteCat {
        float x, y;
        final float vy = 0.000115f;
        final float seed;
        ParachuteCat(float x, float y) {
            this.x = x; this.y = y;
            this.seed = (float) (Math.random() * Math.PI * 2.0);
        }
    }

    private static final class PawBomb {
        float x, y;
        boolean armed;
        long detonatesAt;
        PawBomb(float x, float y) { this.x = x; this.y = y; }
    }

    private static final class LightningStrike {
        final Enemy target;
        final float targetX, targetY, seed;
        final long impactAt;
        final int bonusType; // 0 = enemy, 1 = flying bone, 2 = flying mouse
        boolean resolved;
        LightningStrike(Enemy target, long impactAt, float seed) {
            this(target, target.x, target.y, impactAt, seed, 0);
        }
        LightningStrike(Enemy target, float targetX, float targetY, long impactAt,
                        float seed, int bonusType) {
            this.target = target;
            this.targetX = targetX;
            this.targetY = targetY;
            this.impactAt = impactAt;
            this.seed = seed;
            this.bonusType = bonusType;
        }
    }

    private static final class PowerDrop {
        float x, y;
        final float vy = .00015f;
        final int type;
        final float seed;
        PowerDrop(float x, float y, int type) {
            this.x = x; this.y = y; this.type = type;
            this.seed = (float) (Math.random() * Math.PI * 2.0);
        }
    }

    private static final class Popup {
        final float x;
        float y, life;
        final float maxLife;
        final String text;
        final int colour;
        Popup(float x, float y, String text, int colour, float life) {
            this.x = x; this.y = y; this.text = text; this.colour = colour;
            this.life = life; this.maxLife = life;
        }
    }
}
