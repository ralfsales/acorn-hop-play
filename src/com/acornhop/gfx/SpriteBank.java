package com.acornhop.gfx;

import com.acornhop.core.ElementType;

import java.awt.Color;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Central catalog of all procedural pixel-art sprites for Acorn Hop.
 * Every sprite is hand-crafted as crisp 16x16 (or 32x32) ASCII pixel art so you
 * can read, tweak, or add new sprites right inside Java!
 */
public final class SpriteBank {

    public enum HeroKind {
        FOX("Pip the Fox"),
        FROG("Bramble the Frog");

        private final String displayName;

        HeroKind(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }

        public HeroKind next() {
            return this == FOX ? FROG : FOX;
        }
    }

    public record HeroSprites(
        PixelSprite idle0,
        PixelSprite idle1,
        PixelSprite run0,
        PixelSprite run1,
        PixelSprite jump,
        PixelSprite fall
    ) {}

    public final HeroSprites fox;
    public final HeroSprites frog;

    // World tiles (16x16)
    public final PixelSprite tileGrass;
    public final PixelSprite tileDirt;
    public final PixelSprite tileMossyLog;
    public final PixelSprite tileStone;
    public final PixelSprite tileVinedStone;
    public final PixelSprite tileWaterTop0;
    public final PixelSprite tileWaterTop1;
    public final PixelSprite tileWaterDeep;
    public final PixelSprite tileIce;
    public final PixelSprite tileBush;
    public final PixelSprite tileBushSprout0;
    public final PixelSprite tileBushSprout1;
    public final PixelSprite tileBushSprout2;
    public final PixelSprite tileBushSprout3;
    public final PixelSprite tileBurningBush0;
    public final PixelSprite tileBurningBush1;
    public final PixelSprite tileFire0;
    public final PixelSprite tileFire1;
    public final PixelSprite tileMagma0;
    public final PixelSprite tileMagma1;
    public final PixelSprite tileObsidian;
    public final PixelSprite tileVinedObsidian;
    public final PixelSprite tileIron;
    public final PixelSprite tileVinedIron;
    public final PixelSprite tileIronGrate;
    public final PixelSprite movingPlatform;
    public final PixelSprite rollingBoulder;

    // Collectibles, checkpoints, critters & goal
    public final PixelSprite acorn;
    public final PixelSprite fireflyJar0;
    public final PixelSprite fireflyJar1;
    public final PixelSprite tamingCrystal;
    public final PixelSprite extraLife;
    public final PixelSprite heartPickup;
    public final Map<ElementType, PixelSprite[]> wildHoppers = new EnumMap<>(ElementType.class);
    public final Map<ElementType, PixelSprite[]> wildFlyers = new EnumMap<>(ElementType.class);
    public final Map<ElementType, PixelSprite[]> wildWaterSpiders = new EnumMap<>(ElementType.class);
    public final PixelSprite beetleTamed0;
    public final PixelSprite beetleTamed1;
    public final PixelSprite flyBeetleTamed0;
    public final PixelSprite flyBeetleTamed1;
    public final PixelSprite waterSpiderTamed0;
    public final PixelSprite waterSpiderTamed1;
    public final PixelSprite lightPoleOff;
    public final PixelSprite lightPoleOn;
    public final PixelSprite cozyCabin;

    // Hero special attack projectiles (Fox: Fire/Tame, Frog: Water/Vine)
    public final PixelSprite fireball0;
    public final PixelSprite fireball1;
    public final PixelSprite tameOrb0;
    public final PixelSprite tameOrb1;
    public final PixelSprite waterShot0;
    public final PixelSprite waterShot1;
    public final PixelSprite vineShot0;
    public final PixelSprite vineShot1;
    public final PixelSprite vineWrap;

    // HUD & floating status icons
    public final PixelSprite heartFull;
    public final PixelSprite heartEmpty;
    public final PixelSprite miniAcorn;
    public final PixelSprite miniFirefly;
    public final PixelSprite miniCrystal;
    public final PixelSprite miniHeart;
    public final PixelSprite miniExtraLife;
    public final PixelSprite miniLightPoleOn;
    public final PixelSprite miniLightPoleOff;

    public SpriteBank() {
        Map<Character, Color> p = buildLegend();

        this.fox = buildFox(p);
        this.frog = buildFrog(p);

        this.tileGrass = buildGrassTile(p);
        this.tileDirt = buildDirtTile(p);
        this.tileMossyLog = buildMossyLogTile(p);
        this.tileStone = buildStoneTile(p);
        this.tileVinedStone = buildVinedStoneTile(p);
        this.tileWaterTop0 = buildWaterTopTile(p, false);
        this.tileWaterTop1 = buildWaterTopTile(p, true);
        this.tileWaterDeep = buildWaterDeepTile(p);
        this.tileIce = buildIceTile(p);
        this.tileBush = buildBushTile(p);
        this.tileBushSprout0 = buildBushSproutTile(p, 0);
        this.tileBushSprout1 = buildBushSproutTile(p, 1);
        this.tileBushSprout2 = buildBushSproutTile(p, 2);
        this.tileBushSprout3 = buildBushSproutTile(p, 3);
        this.tileBurningBush0 = buildBurningBushTile(p, false);
        this.tileBurningBush1 = buildBurningBushTile(p, true);
        this.tileFire0 = buildFireHazardTile(p, false);
        this.tileFire1 = buildFireHazardTile(p, true);
        this.tileMagma0 = buildMagmaTile(p, false);
        this.tileMagma1 = buildMagmaTile(p, true);
        this.tileObsidian = buildObsidianTile(p);
        this.tileVinedObsidian = buildVinedObsidianTile(p);
        this.tileIron = buildIronTile(p);
        this.tileVinedIron = buildVinedIronTile(p);
        this.tileIronGrate = buildIronGrateTile(p);
        this.movingPlatform = buildMovingPlatform(p);
        this.rollingBoulder = buildRollingBoulder(p);

        this.acorn = buildAcorn(p);
        this.fireflyJar0 = buildFireflyJar(p, false);
        this.fireflyJar1 = buildFireflyJar(p, true);
        this.tamingCrystal = buildTamingCrystal(p);
        this.extraLife = buildExtraLife(p);
        this.heartPickup = buildHeartPickup(p);

        for (ElementType elem : ElementType.values()) {
            Map<Character, Color> ep = withElementStripe(p, elem);
            wildHoppers.put(elem, new PixelSprite[]{buildBeetle(ep, false, false), buildBeetle(ep, true, false)});
            wildFlyers.put(elem, new PixelSprite[]{buildFlyingBeetle(ep, false, false), buildFlyingBeetle(ep, true, false)});
            wildWaterSpiders.put(elem, new PixelSprite[]{buildWaterSpider(ep, false, false), buildWaterSpider(ep, true, false)});
        }
        this.beetleTamed0 = buildBeetle(p, false, true);
        this.beetleTamed1 = buildBeetle(p, true, true);
        this.flyBeetleTamed0 = buildFlyingBeetle(p, false, true);
        this.flyBeetleTamed1 = buildFlyingBeetle(p, true, true);
        this.waterSpiderTamed0 = buildWaterSpider(p, false, true);
        this.waterSpiderTamed1 = buildWaterSpider(p, true, true);
        this.lightPoleOff = buildLightPole(p, false);
        this.lightPoleOn = buildLightPole(p, true);
        this.cozyCabin = buildCabin(p);

        this.fireball0 = buildFireball(p, false);
        this.fireball1 = buildFireball(p, true);
        this.tameOrb0 = buildTameOrb(p, false);
        this.tameOrb1 = buildTameOrb(p, true);
        this.waterShot0 = buildWaterShot(p, false);
        this.waterShot1 = buildWaterShot(p, true);
        this.vineShot0 = buildVineShot(p, false);
        this.vineShot1 = buildVineShot(p, true);
        this.vineWrap = buildVineWrap(p);

        this.heartFull = buildHeart(p, true);
        this.heartEmpty = buildHeart(p, false);
        this.miniAcorn = buildMiniAcorn(p);
        this.miniFirefly = buildMiniFirefly(p);
        this.miniCrystal = buildMiniCrystal(p);
        this.miniHeart = buildMiniHeart(p);
        this.miniExtraLife = buildMiniExtraLife(p);
        this.miniLightPoleOn = buildMiniLightPole(p, true);
        this.miniLightPoleOff = buildMiniLightPole(p, false);
    }

    public HeroSprites hero(HeroKind kind) {
        return kind == HeroKind.FOX ? fox : frog;
    }

    private static Map<Character, Color> buildLegend() {
        Map<Character, Color> m = new HashMap<>();
        // Outlines & neutral
        m.put('k', new Color(0x2B1B2E)); // Warm dark plum outline
        m.put('w', new Color(0xFFFDF5)); // Crisp cream-white
        m.put('c', new Color(0xFFEBC8)); // Soft warm cream
        m.put('p', new Color(0xFF82A9)); // Cute rosy cheek pink

        // Fox oranges
        m.put('o', new Color(0xFF772B)); // Vivid fox orange
        m.put('O', new Color(0xFFA84C)); // Bright sunlit orange highlight
        m.put('d', new Color(0xCC4B19)); // Deep fox shade

        // Frog & foliage greens
        m.put('g', new Color(0x46C956)); // Vivid leaf green
        m.put('G', new Color(0x8CF279)); // Sunlit lime highlight
        m.put('e', new Color(0x248A4B)); // Deep moss green
        m.put('E', new Color(0x195E3B)); // Forest shadow green

        // Wood & Earth
        m.put('b', new Color(0x9E603B)); // Warm cedar brown
        m.put('B', new Color(0xC98856)); // Sunlit bark highlight
        m.put('t', new Color(0x6E3D26)); // Rich dark soil / bark shadow
        m.put('T', new Color(0x4E2A1B)); // Deep root brown

        // Stone
        m.put('s', new Color(0x8FA3AD)); // Soft stone
        m.put('S', new Color(0xC2D4DB)); // Stone highlight
        m.put('z', new Color(0x5B6E78)); // Stone shadow

        // Mushroom red & berries
        m.put('r', new Color(0xFF4757)); // Vivid toadstool red
        m.put('R', new Color(0xFF7B89)); // Red highlight
        m.put('m', new Color(0xC02942)); // Deep berry shade

        // Gold, amber, fireflies & glass
        m.put('y', new Color(0xFFD53D)); // Golden yellow
        m.put('Y', new Color(0xFFF799)); // Firefly / sparkle pale glow
        m.put('a', new Color(0xF59E0B)); // Rich amber
        m.put('u', new Color(0x70D6FF)); // Glass / cyan sheen
        m.put('U', new Color(0x22A6B3)); // Beetle turquoise shell
        m.put('v', new Color(0x136F7D)); // Deep teal beetle shade

        // Flowers & Taming Crystal magic colors
        m.put('f', new Color(0xFF6B9D)); // Pink meadow flower
        m.put('q', new Color(0xB36BFF)); // Amethyst violet crystal
        m.put('Q', new Color(0xE8C2FF)); // Bright lavender highlight
        m.put('n', new Color(0x6D28D9)); // Deep crystal shadow
        m.put('h', new Color(0xFF5CA8)); // Tamed heart magenta

        // Sparkling lagoon water
        m.put('l', new Color(0x2EC4E6)); // Bright lagoon aqua
        m.put('L', new Color(0x88F0FF)); // Frothy sunlit wave crest
        m.put('i', new Color(0x1482B8)); // Deep lagoon cerulean
        m.put('I', new Color(0x0E5C8A)); // Deepest pond shadow

        // Obsidian & Elemental Stripes
        m.put('j', new Color(0x3D3052)); // Cooled obsidian body
        m.put('J', new Color(0x6D5A8A)); // Obsidian sheen
        m.put('x', new Color(0xFF3344)); // Default element stripe (overridden per ElementType)
        m.put('X', new Color(0xFF9966)); // Default element stripe highlight

        // Robo-bug chassis, brass rivets & glowing LED visors
        m.put('M', new Color(0xD8E6EE)); // Polished chrome highlight
        m.put('Z', new Color(0x2F3D47)); // Dark gunmetal visor & under-chassis
        m.put('P', new Color(0xE89D42)); // Brass/copper rivet & servo joint
        m.put('V', new Color(0x52F2FF)); // Friendly cyan LED visor (tamed)
        return m;
    }

    /** Creates a palette copy where 'x'/'X' map to the foe's elemental stripe color (Red / Blue / Green). */
    private static Map<Character, Color> withElementStripe(Map<Character, Color> base, ElementType element) {
        Map<Character, Color> copy = new HashMap<>(base);
        switch (element) {
            case FIRE -> {
                copy.put('x', new Color(0xFF3344)); // Vivid crimson-red Fire stripe
                copy.put('X', new Color(0xFF9966)); // Bright ember highlight
            }
            case WATER -> {
                copy.put('x', new Color(0x1E96FF)); // Vivid sapphire-blue Water stripe
                copy.put('X', new Color(0x88E5FF)); // Bright aqua highlight
            }
            case GRASS -> {
                copy.put('x', new Color(0x2ECC40)); // Vivid emerald-green Grass stripe
                copy.put('X', new Color(0xA6FF78)); // Sunlit lime highlight
            }
        }
        return copy;
    }

    private static HeroSprites buildFox(Map<Character, Color> p) {
        String[] idle0 = {
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            "..kccpoccoopck..",
            ".kkcccccccccok..",
            "kwokkoOoooook...",
            "kwwkkoOccoook...",
            ".kookoOccoook...",
            "..kkkOooooOkk...",
            "....kdk..kdk....",
            "....kdk..kdk....",
            "....kkk..kkk...."
        };
        String[] idle1 = {
            "................",
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            ".kkccpoccoopck..",
            "kwokcccccccccok.",
            "kwwkkoOoooook...",
            ".kookoOccoook...",
            "..kkkOooooOkk...",
            "....kdk..kdk....",
            "....kdk..kdk....",
            "....kkk..kkk...."
        };
        String[] run0 = {
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            "..kccpoccoopck..",
            "kk.kcccccccccok.",
            "kwwkkoOoooook...",
            ".kwwkoOccoook...",
            "..kkkoOoooOkk...",
            "...kdk....kdk...",
            "..kdk......kdk..",
            "..kkk......kkk..",
            "................"
        };
        String[] run1 = {
            "................",
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            ".kkccpoccoopck..",
            "kwwkcccccccccok.",
            ".kookoOoooook...",
            "..kkkoOccoook...",
            "....kdkkdkkk....",
            "....kdk.kdk.....",
            "....kkk.kkk.....",
            "................"
        };
        String[] jump = {
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            "..kccpoccoopck..",
            "..kcccccccccok..",
            ".kwkoOooooookk..",
            "kwwkoOccooook...",
            "kook.kOoooOk....",
            ".kk..kdk..kdk...",
            "....kdk....kdk..",
            "....kkk....kkk..",
            "................"
        };
        String[] fall = {
            "....kk....kk....",
            "...kdkk..kkdk...",
            "...kOOk..kOOk...",
            "...kOOkkkkOOk...",
            "..kOOoOOOOoOOk..",
            "..kOooooooooOk..",
            "..kOokwoookwok..",
            "..kccpoccoopck..",
            ".kwkcccccccccok.",
            "kwwkkoOoooook...",
            ".kookoOccoook...",
            "..kk.kOoooOkk...",
            "...kdk....kdk...",
            "...kkk....kkk...",
            "................",
            "................"
        };
        return new HeroSprites(
            new PixelSprite(idle0, p),
            new PixelSprite(idle1, p),
            new PixelSprite(run0, p),
            new PixelSprite(run1, p),
            new PixelSprite(jump, p),
            new PixelSprite(fall, p)
        );
    }

    private static HeroSprites buildFrog(Map<Character, Color> p) {
        String[] idle0 = {
            "................",
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            ".kggkggggggkggk.",
            "..kggccccccggk..",
            "..kegccccccgek..",
            "..kegccccccgek..",
            "...keeeeeeeeek..",
            "...kge....kge...",
            "..kggk....kggk..",
            "..kkkk....kkkk.."
        };
        String[] idle1 = {
            "................",
            "................",
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            ".kggkcccccckggk.",
            "..kegccccccgek..",
            "..kegccccccgek..",
            "...keeeeeeeeek..",
            "...kge....kge...",
            "..kggk....kggk..",
            "..kkkk....kkkk.."
        };
        String[] run0 = {
            "................",
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            "..kggccccccggk..",
            "..kegccccccgek..",
            "...keeeeeeeeek..",
            "..kge......kge..",
            ".kggk......kggk.",
            ".kkkk......kkkk.",
            "................",
            "................"
        };
        String[] run1 = {
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            "..kggccccccggk..",
            "..kegccccccgek..",
            "...keeeeeeeeek..",
            "....kge..kge....",
            "....kggkkggk....",
            "....kkkkkkkk....",
            "................",
            "................",
            "................"
        };
        String[] jump = {
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            "..kggccccccggk..",
            "..kegccccccgek..",
            "...kegccccgek...",
            "..kgeeeeeeeegk..",
            ".kggk......kggk.",
            ".kkk........kkk.",
            "................",
            "................",
            "................"
        };
        String[] fall = {
            "................",
            "...kkk....kkk...",
            "..kGGgk..kGGgk..",
            "..kGkwk..kGkwk..",
            "..kGkkk..kGkkk..",
            ".kGGGGggggGGGGk.",
            ".kGggggggggggGk.",
            ".kggpggggggpggk.",
            "..kggccccccggk..",
            ".kkegccccccgekk.",
            "kggkeeeeeeeeekgk",
            ".kkk........kkk.",
            "................",
            "................",
            "................",
            "................"
        };
        return new HeroSprites(
            new PixelSprite(idle0, p),
            new PixelSprite(idle1, p),
            new PixelSprite(run0, p),
            new PixelSprite(run1, p),
            new PixelSprite(jump, p),
            new PixelSprite(fall, p)
        );
    }

    private static PixelSprite buildGrassTile(Map<Character, Color> p) {
        String[] rows = {
            "GGGGggGGGyGGGfGG",
            "ggGGGGggggGGGGgg",
            "egggggggggggggge",
            "eeeggeeeeeeggeee",
            "tEeeetttttteeEtb",
            "btEetbbBbbbbtEbb",
            "bbbbtbbbbbbbbbbb",
            "bbBbbbbtbbbbBbbb",
            "bbbbbbbbtbbbbbbb",
            "btbbbbbbbbbbtbbb",
            "bbtbbbbBbbbbbbbb",
            "bbbbbbbbbbbbtbbb",
            "bbbbtbbbbbbbbbbb",
            "bbBbbbbbbbbtbbbb",
            "tbbbbtbbbbbbbbtb",
            "ttbbtttbbbbbtttt"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildDirtTile(Map<Character, Color> p) {
        String[] rows = {
            "bbbbtbbbbbbtbbbb",
            "bbBbbbbbbbbbbbbb",
            "bbbbbbbbtbbbbBbb",
            "btbbbbbbbbbbbbbb",
            "bbbbbbBbbbbtbbbb",
            "bbbbbbbbbbbbbbbb",
            "bbtbbbbbbtbbbbtb",
            "bbbbbbbbbbbbbbbb",
            "bbbbBbbbbbbbbbbb",
            "tbbbbbbbbtbbbbbb",
            "bbbbbtbbbbbbbBbb",
            "bbbbbbbbbbbbbbbb",
            "bbtbbbbbbbBbbbbb",
            "bbbbbbtbbbbbbtbb",
            "bbbbbbbbbbbbbbbb",
            "tbbbbtbbbbbtbbbb"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMossyLogTile(Map<Character, Color> p) {
        String[] rows = {
            "kGGGGggGGGggGGGk",
            "kggGGGGggggGGggk",
            "keeggeBBeeggeBBk",
            "kBBBeBBBBBeBBBBk",
            "kbbbbbbbbbbbbbbk",
            "ktbbtbbbbtbbtbbk",
            "kttttttttttttttk",
            ".kkkkkkkkkkkkkk.",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildStoneTile(Map<Character, Color> p) {
        String[] rows = {
            "kSSSSSSSkSSSSSSk",
            "kSsssssszSsssssk",
            "kSsssssszSsssssk",
            "kSssGssszSsssssk",
            "kzzzzzzzzzzzzzzk",
            "kSSSkSSSSSSSkSSk",
            "kssszSsssssszssk",
            "kssszSsssssszssk",
            "kssszSsssGsszssk",
            "kzzzzzzzzzzzzzzk",
            "kSSSSSSSkSSSSSSk",
            "kSsssssszSsssssk",
            "kSsssssszSsssssk",
            "kSsssssszSsssssk",
            "kzzzzzzzzzzzzzzk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildVinedStoneTile(Map<Character, Color> p) {
        String[] rows = {
            "kSGGSSSkSSSSGGSk",
            "kSggGsszSssGggsk",
            "kSsGgeGzSsGeGssk",
            "kSssGeGGzGegsssk",
            "kzzzzGggGgezzzzk",
            "kSSSkGGfgGSkSSSk",
            "kssszGegGggzsssk",
            "kssGGeGssGeGsssk",
            "kGGggGsssSGggGsk",
            "kGgeGzzzzzzGegGk",
            "kSGeGSSkSSSGegSk",
            "kSsGggSzSssGggsk",
            "kSssGgeGGssGsssk",
            "kSsssfGGgeGssssk",
            "kzzzzzzGGgzzzzzk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildWaterTopTile(Map<Character, Color> p, boolean waveShift) {
        String[] frame0 = {
            "................",
            "................",
            "..wwLL....wwLL..",
            "LLllllLLLLllllLL",
            "llllllllllllllll",
            "llLLlllllllLLlll",
            "llllllllllllllll",
            "lillllllllllilll",
            "iillliiiillliill",
            "iiiiiiLLiiiiiiii",
            "iiiiiiiiiiiiiiii",
            "iiIiiiiiiiiIiiii",
            "iiiIiiiiiiiiiIii",
            "iiiiiiiiiiiiiiii",
            "iIiiiiIiiiiIiiii",
            "iiIiiiiiiIiiiiIi"
        };
        String[] frame1 = {
            "................",
            "................",
            "....wwLL....wwLL",
            "llLLllllLLLLllll",
            "llllllllllllllll",
            "llllllLLllllllLL",
            "llllllllllllllll",
            "lllillllllllllil",
            "iiiillliiiilllii",
            "iLLiiiiiiiiiiiii",
            "iiiiiiiiiiiiiiii",
            "iiiiIiiiiiiiiIii",
            "iIiiiiiiIiiiiiii",
            "iiiiiiiiiiiiiiii",
            "iiiIiiiiIiiiiIii",
            "IiiiiIiiiiiiIiii"
        };
        return new PixelSprite(waveShift ? frame1 : frame0, p);
    }

    private static PixelSprite buildWaterDeepTile(Map<Character, Color> p) {
        String[] rows = {
            "iiiiiiiiiiiiiiii",
            "iiIiiiiiiiiIiiii",
            "iiiiiiiliiiiiiii",
            "iiiiiiiiiiiiIiii",
            "iIiiiiiiiiiiiiii",
            "iiiiiiiIiiiiiiii",
            "iiiiiiiiiiiliiii",
            "iiiIiiiiiiiiiiii",
            "iiiiiiiiIiiiiiii",
            "iliiiiiiiiiiiiIi",
            "iiiiIiiiiiiiiiii",
            "iiiiiiiiiiIiiiii",
            "iIiiiiiiiiiiiiii",
            "iiiiiiiliiiiIiii",
            "iiiiiiiiiiiiiiii",
            "iiiIiiiiiiIiiiii"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildIceTile(Map<Character, Color> p) {
        String[] rows = {
            "kLLLLLLLLLLLLLLk",
            "kLwwLLLLLLwwLLLk",
            "kLwLLLLLLwLLLLLk",
            "kLLllLLLLLLllLLk",
            "kLLllllLLllllLLk",
            "kLllllwLLllllLLk",
            "kLlllwLLLLllLLLk",
            "kLLllllllllllLLk",
            "kLLllLLLLllLLllk",
            "kLLlLLLLlllllllk",
            "kLlllllllwlllllk",
            "kLllllllwllllllk",
            "kllLlllllllllllk",
            "kllllllllllllllk",
            "kiiiiiiiiiiiiiik",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildBushTile(Map<Character, Color> p) {
        String[] rows = {
            "...kkkk..kkkk...",
            "..kGGGGkkGGGGk..",
            ".kGGggGGGGggGGk.",
            "kGGggfggggggGGgk",
            "kGggggggggfggggk",
            "kggggggggggggggk",
            "kggeggggggeggggk",
            "kegggfggggggeggk",
            "keggggggggggggek",
            "keggeggggggeggek",
            "keeggggggggggeek",
            "keeeegggggeeeeek",
            ".keeeeeeeeeeeek.",
            ".kEEtteeeettEEk.",
            "..kkttEEEEttkk..",
            "....kkkkkkkk...."
        };
        return new PixelSprite(rows, p);
    }

    /** 4-stage pixel-art seedling-to-shrub growth sprites for ground bushes regenerating over 10 seconds! */
    private static PixelSprite buildBushSproutTile(Map<Character, Color> p, int stage) {
        String[] s0 = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".....kk..kk.....",
            "....kGGkkGgk....",
            ".....kgeegk.....",
            ".....kkekkk.....",
            "....ktteettk....",
            "...kkkkkkkkkk..."
        };
        String[] s1 = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "....kkk..kkk....",
            "...kGGgkkgGgk...",
            "...kgggkkeegk...",
            "....kkgeegkk....",
            "......keek......",
            ".....kgeek......",
            "....kkteetkk....",
            "...kttEEEEttk...",
            "..kkkkkkkkkkkk.."
        };
        String[] s2 = {
            "................",
            "................",
            "................",
            "................",
            "................",
            ".....kkkkkk.....",
            "...kkGGggGGkk...",
            "..kGggfggggGgk..",
            "..kgggegggeggk..",
            ".keggggggggggek.",
            ".keggeggggeggek.",
            "..keeggggggeek..",
            "..keeeeegeeeek..",
            "...kEEteetEEk...",
            "..kkttEEEEttkk..",
            "..kkkkkkkkkkkk.."
        };
        String[] s3 = {
            "................",
            "................",
            "....kkkkkkkk....",
            "..kkGGggggGGkk..",
            ".kGGggfggggGGgk.",
            ".kGggggggggfggk.",
            "kggggggggggggggk",
            "kggeggggggeggggk",
            "kegggfggggggeggk",
            "keggggggggggggek",
            "keggeggggggeggek",
            "keeggggggggggeek",
            ".keeeegggggeeeek",
            ".kEEtteeeettEEk.",
            "..kkttEEEEttkk..",
            "...kkkkkkkkkk..."
        };
        String[] chosen = switch (stage) {
            case 0 -> s0;
            case 1 -> s1;
            case 2 -> s2;
            default -> s3;
        };
        return new PixelSprite(chosen, p);
    }

    private static PixelSprite buildBurningBushTile(Map<Character, Color> p, boolean alt) {
        String[] f0 = {
            "..kO...kY..kO...",
            ".koOk.kOykkOyk..",
            ".kOyykOyyOkOyk..",
            "kGoyyOyyyyOoyGgk",
            "kGgroOyywwOorggk",
            "kggrrOyyyyOrrggk",
            "kggroOrrrrOogggk",
            "kegggOooooOgeggk",
            "keggggggggggggek",
            "keggeggggggeggek",
            "keeggggggggggeek",
            "keeeegggggeeeeek",
            ".keeeeeeeeeeeek.",
            ".kEEtteeeettEEk.",
            "..kkttEEEEttkk..",
            "....kkkkkkkk...."
        };
        String[] f1 = {
            "...kY..kO...kY..",
            "..kOykkoOk.kOyk.",
            ".kOyyOkOyykOyyk.",
            "kGoyyOyyyyOoyGgk",
            "kGgroOywyyOorggk",
            "kggrrOyyyyOrrggk",
            "kggroOrrrrOogggk",
            "kegggOooooOgeggk",
            "keggggggggggggek",
            "keggeggggggeggek",
            "keeggggggggggeek",
            "keeeegggggeeeeek",
            ".keeeeeeeeeeeek.",
            ".kEEtteeeettEEk.",
            "..kkttEEEEttkk..",
            "....kkkkkkkk...."
        };
        return new PixelSprite(alt ? f1 : f0, p);
    }

    private static PixelSprite buildFireHazardTile(Map<Character, Color> p, boolean alt) {
        String[] f0 = {
            ".......kk.......",
            "......kOyk......",
            ".....kOyyk..k...",
            "...k.koOyk.kok..",
            "..kokkoOyykOyk..",
            "..kOykroOyyOyk..",
            ".kroOyrroOyyOrk.",
            ".krrOyyrrOyyrrk.",
            ".krroOyyyyOorrk.",
            "krrroOyyyyOorrrk",
            "kmmrroOwwOorrmmk",
            "kmmmrroOOorrmmmk",
            ".ktttmmmmmmtttk.",
            ".kttttttttttttk.",
            "..kttttttttttk..",
            "...kkkkkkkkkk..."
        };
        String[] f1 = {
            "......kk........",
            ".....kOyk.......",
            "..k..kOyyk......",
            ".kok.koOyk.k....",
            ".kOykkoOyykok...",
            "..kOykroOyOyk...",
            ".kroOyrroOyyOrk.",
            ".krrOyyrrOyyrrk.",
            ".krroOyyyyOorrk.",
            "krrroOyyyyOorrrk",
            "kmmrroOwwOorrmmk",
            "kmmmrroOOorrmmmk",
            ".ktttmmmmmmtttk.",
            ".kttttttttttttk.",
            "..kttttttttttk..",
            "...kkkkkkkkkk..."
        };
        return new PixelSprite(alt ? f1 : f0, p);
    }

    private static PixelSprite buildMagmaTile(Map<Character, Color> p, boolean alt) {
        String[] f0 = {
            "................",
            "................",
            "..yyOO....yyOO..",
            "OOooooOOOOooooOO",
            "ooOOooooooooOOoo",
            "orrooOyyyyOoorro",
            "rrrrroOOOOorrrrr",
            "rrmrrrroorrrrmrr",
            "mrmmmrrrrrrmmmrm",
            "mmmmmrrOOrmmmmmm",
            "mmmmmmoOOommmmmm",
            "mmmmmmroormmmmmm",
            "mrmmmmmmmmmmmrmm",
            "mmrrmmmmmmmrrmmm",
            "mmmmmmmmmmmmmmmm",
            "mrmmmmmmrmmmmmrm"
        };
        String[] f1 = {
            "................",
            "................",
            "....yyOO....yyOO",
            "ooOOooooOOOOoooo",
            "ooooOOooooooooOO",
            "oorrooOyyyyOoorr",
            "rrrrrroOOOOorrrr",
            "rrrmrrrroorrrrmr",
            "mmrmmmrrrrrrmmmr",
            "mmmmmmrrOOrmmmmm",
            "mmmmmmmoOOommmmm",
            "mmmmmmmroormmmmm",
            "mmrmmmmmmmmmmmrm",
            "mmmrrmmmmmmmrrmm",
            "mmmmmmmmmmmmmmmm",
            "mmrmmmmmmrmmmmmr"
        };
        return new PixelSprite(alt ? f1 : f0, p);
    }

    private static PixelSprite buildObsidianTile(Map<Character, Color> p) {
        String[] rows = {
            "kJJJJJJJkJJJJJJk",
            "kJjjjjjjkJjjjjjk",
            "kJjjJJjjkJjjjjjk",
            "kJjjjjjjkJjjJjjk",
            "kkkkkkkkkkkkkkkk",
            "kJJJkJJJJJJJkJJk",
            "kjjjkJjjjjjjkjjk",
            "kjjjkJjjJjjjkjjk",
            "kjjjkJjjjjjjkjjk",
            "kkkkkkkkkkkkkkkk",
            "kJJJJJJJkJJJJJJk",
            "kJjjjjjjkJjjjjjk",
            "kJjjJjjjkJjjJJjk",
            "kJjjjjjjkJjjjjjk",
            "kjjjjjjjkjjjjjjk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildVinedObsidianTile(Map<Character, Color> p) {
        String[] rows = {
            "kJGGJJJkJJJJGGJk",
            "kJggGjjkJjjGggjk",
            "kJjGgeGkJjeGjjjk",
            "kJjjGeGGkGegjjjk",
            "kkkkkGggGgekkkkk",
            "kJJJkGGfgGJkJJJk",
            "kjjjkGegGggkjjjk",
            "kjjGGeGjjGeGjjjk",
            "kGGggGjjjJGggGjk",
            "kGgeGkkkkkkGegGk",
            "kJGeGJJkJJJGegJk",
            "kJjGggJkJjjGggjk",
            "kJjjGgeGGjjGjjjk",
            "kJjjjfGGgeGjjjjk",
            "kjjjjjjGGgjjjjjk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildAcorn(Map<Character, Color> p) {
        String[] rows = {
            ".......kk.......",
            "......kttk......",
            "....kkttttkk....",
            "...ktBtbBtbBk...",
            "...kttttttttk...",
            "..kkkkkkkkkkkk..",
            "...kaayyyaaak...",
            "...kaYyyyaaak...",
            "...kaayyaaaak...",
            "....kaaaaaak....",
            "....kbaaaabk....",
            ".....kbaabk.....",
            "......kbbk......",
            ".......kk.......",
            "................",
            "................"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildFireflyJar(Map<Character, Color> p, boolean alt) {
        String[] frame0 = {
            ".....kkkkkk.....",
            ".....kBBBBk.....",
            "....kkkkkkkk....",
            "...kuuwwwwuuk...",
            "..kuwuuuuuuwuk..",
            "..kuuuwYYwuuuk..",
            "..kuuwwYYwwuuk..",
            "..kuuuuyyuuuuk..",
            "..kuuuuyyuuuuk..",
            "..kuuuuuuuuuuk..",
            "..kuwuuuuuuwuk..",
            "...kuuuuuuuuk...",
            "....kkkkkkkk....",
            "................",
            "................",
            "................"
        };
        String[] frame1 = {
            ".....kkkkkk.....",
            ".....kBBBBk.....",
            "....kkkkkkkk....",
            "...kuuwwwwuuk...",
            "..kuwuuuuuuwuk..",
            "..kuuuuuuuuuuk..",
            "..kuuuwYYwuuuk..",
            "..kuuwwYYwwuuk..",
            "..kuuuuyyuuuuk..",
            "..kuuuuuuuuuuk..",
            "..kuwuuuuuuwuk..",
            "...kuuuuuuuuk...",
            "....kkkkkkkk....",
            "................",
            "................",
            "................"
        };
        return new PixelSprite(alt ? frame1 : frame0, p);
    }

    private static PixelSprite buildBeetle(Map<Character, Color> p, boolean step, boolean tamed) {
        // Undercover Beetle-Bot: riveted chrome dome, blinking antenna, glowing LED visor & spring-piston legs!
        String[] frame0 = tamed ? new String[]{
            "................",
            "...........kVk..",
            "............k...",
            "....kkkkkkkk....",
            "..kkQhkYYkhQkk..",
            ".kQQhskyykshQQk.",
            ".kQhPskyyksZZZk.",
            "kqqhhskyykZwVZk.",
            "kqqqqskyykZZZZk.",
            "kZZZZZZZZZZZZZk.",
            ".kkkkkkkkkkkkkk.",
            "..kPk..kPk..kPk.",
            ".kMz..kMz..kMz..",
            ".kkk..kkk..kkk..",
            "................",
            "................"
        } : new String[]{
            "................",
            "...........kyk..",
            "............k...",
            "....kkkkkkkk....",
            "..kkMSkxxkSMkk..",
            ".kMMSskXXksSMMk.",
            ".kMsPskxxksZZZk.",
            "kzsSSskxxkZryZk.",
            "kzzzzskxxkZZZZk.",
            "kZZZZZZZZZZZZZk.",
            ".kkkkkkkkkkkkkk.",
            "..kPk..kPk..kPk.",
            ".kSz..kSz..kSz..",
            ".kkk..kkk..kkk..",
            "................",
            "................"
        };
        String[] frame1 = tamed ? new String[]{
            "................",
            "................",
            "...........kwk..",
            "....kkkkkkkk....",
            "..kkQhkYYkhQkk..",
            ".kQQhskyykshQQk.",
            ".kQhPskyyksZZZk.",
            "kqqhhskyykZVwZk.",
            "kqqqqskyykZZZZk.",
            "kZZZZZZZZZZZZZk.",
            ".kkkkkkkkkkkkkk.",
            "..kPk..kPk..kPk.",
            "..kMz..kMz..kMz.",
            "..kkk..kkk..kkk.",
            "................",
            "................"
        } : new String[]{
            "................",
            "................",
            "...........kYk..",
            "....kkkkkkkk....",
            "..kkMSkxxkSMkk..",
            ".kMMSskXXksSMMk.",
            ".kMsPskxxksZZZk.",
            "kzsSSskxxkZyrZk.",
            "kzzzzskxxkZZZZk.",
            "kZZZZZZZZZZZZZk.",
            ".kkkkkkkkkkkkkk.",
            "..kPk..kPk..kPk.",
            "..kSz..kSz..kSz.",
            "..kkk..kkk..kkk.",
            "................",
            "................"
        };
        return new PixelSprite(step ? frame1 : frame0, p);
    }

    private static PixelSprite buildFlyingBeetle(Map<Character, Color> p, boolean wingsDown, boolean tamed) {
        // Undercover Wing-Bot: holo-mechanical wings on brass rotor hubs, tail jet, riveted shell & LED visor!
        String[] upWild = {
            "..kkk......kkk..",
            ".kMuwk....kwuMk.",
            ".kuwwuk..kuwwuk.",
            "..kPPkk..kkPPk..",
            "...kkSkxxkSkk...",
            "..kMSskXXksSMk..",
            "ykMsPskxxksZZZk.",
            "okzSSskxxkZryZk.",
            ".kzzzskxxkZZZZk.",
            "..kZZZZZZZZZZk..",
            "...kkkkkkkkkk...",
            "...kSz....kSz...",
            "....kk....kk....",
            "................",
            "................",
            "................"
        };
        String[] downWild = {
            "................",
            "................",
            ".....kkPPkk.....",
            "...kkSkxxkSkk...",
            "..kMSskXXksSMk..",
            "kkMsPskxxksZZZkk",
            "kwkSSskxxkZyrZwk",
            "kuwkzskxxkZZkwuk",
            ".kwwkZZZZZZkwwk.",
            "..kkZZZZZZZZkk..",
            "...kkkkkkkkkk...",
            "....kSz..kSz....",
            ".....kk..kk.....",
            "................",
            "................",
            "................"
        };
        String[] upTamed = {
            "..kkk......kkk..",
            ".kMQwk....kwQMk.",
            ".kQwwQk..kQwwQk.",
            "..kPPkk..kkPPk..",
            "...kkhkYYkhkk...",
            "..kQQhkyykshQk..",
            "VkQhPskyyksZZZk.",
            "wkqhhskyykZwVZk.",
            ".kqqqskyykZZZZk.",
            "..kZZZZZZZZZZk..",
            "...kkkkkkkkkk...",
            "...kMz....kMz...",
            "....kk....kk....",
            "................",
            "................",
            "................"
        };
        String[] downTamed = {
            "................",
            "................",
            ".....kkPPkk.....",
            "...kkhkYYkhkk...",
            "..kQQhkyykshQk..",
            "kkQhPskyyksZZZkk",
            "kwkhhskyykZVwZwk",
            "kQwkqskyykZZkwQk",
            ".kwwkZZZZZZkwwk.",
            "..kkZZZZZZZZkk..",
            "...kkkkkkkkkk...",
            "....kMz..kMz....",
            ".....kk..kk.....",
            "................",
            "................",
            "................"
        };
        String[] chosen = tamed
            ? (wingsDown ? downTamed : upTamed)
            : (wingsDown ? downWild : upWild);
        return new PixelSprite(chosen, p);
    }

    private static PixelSprite buildWaterSpider(Map<Character, Color> p, boolean glide, boolean tamed) {
        // Undercover Strider-Bot: metallic buoy-dome, radar mast, twin LED visor & articulated hydro-ski legs!
        String[] wild0 = {
            "................",
            ".......kyk......",
            "........k.......",
            "....kkkkkkkk....",
            "..kkMSkxxkSMkk..",
            ".kMMSskXXksSMMk.",
            ".kMsPskxxkZZZZk.",
            ".kzzzskxxkZyZyk.",
            "..kZZZZZZZZZZk..",
            "..kkkkkkkkkkkk..",
            ".kP..kP..kP..kP.",
            "kS...kS..kS...kS",
            "Lu...Lu..Lu...Lu",
            "LL...LL..LL...LL",
            "................",
            "................"
        };
        String[] wild1 = {
            "................",
            "................",
            ".......kYk......",
            "....kkkkkkkk....",
            "..kkMSkxxkSMkk..",
            ".kMMSskXXksSMMk.",
            ".kMsPskxxkZZZZk.",
            ".kzzzskxxkZyZyk.",
            "..kZZZZZZZZZZk..",
            "..kkkkkkkkkkkk..",
            ".kP..kP..kP..kP.",
            ".kS..kS..kS..kS.",
            "LLu..LL..LL..uLL",
            "................",
            "................",
            "................"
        };
        String[] tamed0 = {
            "................",
            ".......kVk......",
            "........k.......",
            "....kkkkkkkk....",
            "..kkQhkYYkhQkk..",
            ".kQQhskyykshQQk.",
            ".kQhPskyykZZZZk.",
            ".kqqqskyykZVZVk.",
            "..kZZZZZZZZZZk..",
            "..kkkkkkkkkkkk..",
            ".kP..kP..kP..kP.",
            "kM...kM..kM...kM",
            "Lu...Lu..Lu...Lu",
            "LL...LL..LL...LL",
            "................",
            "................"
        };
        String[] tamed1 = {
            "................",
            "................",
            ".......kwk......",
            "....kkkkkkkk....",
            "..kkQhkYYkhQkk..",
            ".kQQhskyykshQQk.",
            ".kQhPskyykZZZZk.",
            ".kqqqskyykZVZVk.",
            "..kZZZZZZZZZZk..",
            "..kkkkkkkkkkkk..",
            ".kP..kP..kP..kP.",
            ".kM..kM..kM..kM.",
            "LLu..LL..LL..uLL",
            "................",
            "................",
            "................"
        };
        String[] chosen = tamed
            ? (glide ? tamed1 : tamed0)
            : (glide ? wild1 : wild0);
        return new PixelSprite(chosen, p);
    }

    private static PixelSprite buildTamingCrystal(Map<Character, Color> p) {
        String[] rows = {
            ".......kk.......",
            "......kQqk......",
            ".....kQwqqk.....",
            "....kQwwqqnk....",
            "...kQwQqqqnnk...",
            "...kQQqqqnnnk...",
            "...kQqqqqnnnk...",
            "...kqqqqqnnnk...",
            "....kqqqnnnk....",
            "....kqqqnnk.....",
            ".....kqnnk......",
            "......kkn.......",
            ".......k........",
            "................",
            "................",
            "................"
        };
        // Clean symmetric bottom outline
        rows[11] = "......knnk......";
        rows[12] = ".......kk.......";
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildFireball(Map<Character, Color> p, boolean alt) {
        String[] frame0 = {
            "....kk....",
            "..kkoOk...",
            ".koOyyOk..",
            "roOywwyOk.",
            "oOyywwyyOk",
            "roOywwyOk.",
            ".koOyyOk..",
            "..kkoOk...",
            "....kk....",
            ".........."
        };
        String[] frame1 = {
            "...kk.....",
            ".kkoOk....",
            "roOyyOk...",
            ".oOywwyOk.",
            "oOyywwyyOk",
            ".oOywwyOk.",
            "roOyyOk...",
            ".kkoOk....",
            "...kk.....",
            ".........."
        };
        return new PixelSprite(alt ? frame1 : frame0, p);
    }

    private static PixelSprite buildTameOrb(Map<Character, Color> p, boolean alt) {
        String[] frame0 = {
            "....kk....",
            "...kQqk...",
            "..kQwwqk..",
            ".kQhwwhqk.",
            "kQQwwwwQQk",
            ".kQhwwhqk.",
            "..kQwwqk..",
            "...kQqk...",
            "....kk....",
            ".........."
        };
        String[] frame1 = {
            "....kk....",
            "..kkQqk...",
            ".kQQwwQQk.",
            ".kQhwwhqk.",
            "kQhwwwwhQk",
            ".kQhwwhqk.",
            ".kQQwwQQk.",
            "..kkQqk...",
            "....kk....",
            ".........."
        };
        return new PixelSprite(alt ? frame1 : frame0, p);
    }

    private static PixelSprite buildWaterShot(Map<Character, Color> p, boolean alt) {
        String[] frame0 = {
            "....kk....",
            "..kkLLk...",
            ".kLLwwLk..",
            "iLLwwllLk.",
            "lLllllllLk",
            "iLLllllLk.",
            ".kLllllk..",
            "..kkllk...",
            "....kk....",
            ".........."
        };
        String[] frame1 = {
            "...kk.....",
            ".kkLLk....",
            "iLLwwLk...",
            ".LwwlllLk.",
            "lLllllllLk",
            ".LlllllLk.",
            "iLLllllk..",
            ".kkllk....",
            "...kk.....",
            ".........."
        };
        return new PixelSprite(alt ? frame1 : frame0, p);
    }

    private static PixelSprite buildVineShot(Map<Character, Color> p, boolean alt) {
        String[] frame0 = {
            "...kkk....",
            "..kGGgk...",
            ".kGggGgk..",
            "kegGGggfk.",
            "keggggggk.",
            ".kegGggk..",
            "..keegk...",
            "...kkk....",
            "..........",
            ".........."
        };
        String[] frame1 = {
            "....kkk...",
            "...kGGgk..",
            "..kGggGgk.",
            ".kfgGGggk.",
            ".kegggggk.",
            "..kegGgk..",
            "...keegk..",
            "....kkk...",
            "..........",
            ".........."
        };
        return new PixelSprite(alt ? frame1 : frame0, p);
    }

    private static PixelSprite buildVineWrap(Map<Character, Color> p) {
        String[] rows = {
            "................",
            "................",
            "................",
            "....kG....fk....",
            "...kegk..kGgk...",
            "..kegGGkkGgek...",
            ".kegk..kk..gek..",
            "keGk.kGggk..eGk.",
            "kegkkGgeeGk.egk.",
            ".kGggk..kegGgk..",
            ".keegk..kgggek..",
            "..kGggkkggGgk...",
            "...kfggggGek....",
            "....kkkkkkk.....",
            "................",
            "................"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildLightPole(Map<Character, Color> p, boolean lit) {
        String[] off = {
            "......kkkk......",
            ".....kzzzzk.....",
            ".....kzsszk.....",
            "....kzzzzzzk....",
            "....kzsuuszk....",
            "....kzsuuszk....",
            "....kzzzzzzk....",
            ".....kttttk.....",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            ".....kgebbk.....",
            "....kggggbbk....",
            "....kkkkkkkk...."
        };
        String[] on = {
            "......kkkk......",
            ".....kzzzzk.....",
            ".....kzYYzk.....",
            "....kzzzzzzk....",
            "....kzyYYyzk....",
            "....kzyYYyzk....",
            "....kzzzzzzk....",
            ".....kttttk.....",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            "......kbbk......",
            ".....kgebbk.....",
            "....kggggbbk....",
            "....kkkkkkkk...."
        };
        return new PixelSprite(lit ? on : off, p);
    }

    private static PixelSprite buildCabin(Map<Character, Color> p) {
        String[] rows = {
            "......................kkkk......",
            "......................ksszk.....",
            "............kkkkkkkk..ksszk.....",
            ".........kkkGGGGGGGGkkksszk.....",
            ".......kkGGGggggggggGGGsszk.....",
            ".....kkGGggggggggggggggGGkk.....",
            "....kGggggggggggggggggggggGk....",
            "...kgggggegggggggggggeggggggk...",
            "..keggggeeeggggggggeeegggggeek..",
            ".keeeeeeeekkkkkkkkkkkeeeeeeeeek.",
            "kkkkkkkkkkBbbbbbbbbbbBkkkkkkkkkk",
            "...kbbbbbbbbbbbbbbbbbbbbbbbbk...",
            "...kbBBBBbbbbbbbbbbbbbbBBBBbk...",
            "...kbbbbbbkkkkkkkkkkkkbbbbbbk...",
            "...kbbbbbkYYYYyyyyYYYYkbbbbbk...",
            "...kbbbbbkYYYYkyykYYYYkbbbbbk...",
            "...kbbbbbkYYYYkyykYYYYkbbbbbk...",
            "...kbbbbbkttttkttkttttkbbbbbk...",
            "...kbbbbbbkkkkkkkkkkkkbbbbbbk...",
            "...kbbbbbbbbbbbbbbbbbbbbbbbbk...",
            "...kbbbbbbbbbbbbbbbbbbbbbbbbk...",
            "...kbbbbbbbbbbbbbbbbbbbbbbbbk...",
            "...kbbbbbkkkkkkkkkkkkbbbbbttk...",
            "...kbbbbkBbbbbbbbbbbBkbbbbttk...",
            "...kbbbbkBbbbbbbbbbbBkbbbbttk...",
            "...kbbbbkBbbbbbbbybbBkbbbbttk...",
            "...kbbbbkBbbbbbbbybbBkbbbbttk...",
            "...kbbbbkBbbbbbbbbbbBkbbbbttk...",
            "..kggbbbkBbbbbbbbbbbBkbbbggttk..",
            ".kggggbbkBbbbbbbbbbbBkbbggggttk.",
            ".keeeeeekttttttttttttkeeeeeeeek.",
            ".kkkkkkkkkkkkkkkkkkkkkkkkkkkkkk."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildHeart(Map<Character, Color> p, boolean full) {
        String[] fullRows = {
            ".kkk..kkk.",
            "kRRrkkrrrk",
            "kRrrrrrrrr",
            "krrrrrrrrk",
            ".krrrrrmk.",
            "..krrrmk..",
            "...krmk...",
            "....kk...."
        };
        String[] emptyRows = {
            ".kkk..kkk.",
            "kzzzkkzzzk",
            "kzzzzzzzzk",
            "kzzzzzzzzk",
            ".kzzzzzzk.",
            "..kzzzzk..",
            "...kzzk...",
            "....kk...."
        };
        // Fix edge pixel on row 2 for full heart
        fullRows[2] = "kRrrrrrrrk";
        return new PixelSprite(full ? fullRows : emptyRows, p);
    }

    private static PixelSprite buildMiniAcorn(Map<Character, Color> p) {
        String[] rows = {
            "...kk...",
            ".kkttkk.",
            "kttttttk",
            ".kaYyak.",
            ".kaaaak.",
            "..kbbk..",
            "...kk..."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMiniFirefly(Map<Character, Color> p) {
        String[] rows = {
            "..kYYk..",
            ".kYYYYk.",
            "kYYyyYYk",
            ".kYYYYk.",
            "..kYYk.."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMiniCrystal(Map<Character, Color> p) {
        String[] rows = {
            "...k...",
            "..kQk..",
            ".kQwqk.",
            "kQQqnnk",
            ".kqnnk.",
            "..knk..",
            "...k..."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMiniHeart(Map<Character, Color> p) {
        String[] rows = {
            ".h.h.",
            "hhhhh",
            "hhhhh",
            ".hhh.",
            "..h.."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMiniLightPole(Map<Character, Color> p, boolean lit) {
        String[] on = {
            "..kkk..",
            ".kzyzk.",
            "kzyYYzk",
            ".kzyzk.",
            "..kkk..",
            "...k...",
            "..kkk.."
        };
        String[] off = {
            "..kkk..",
            ".kzszk.",
            "kzssszk",
            ".kzszk.",
            "..kkk..",
            "...k...",
            "..kkk.."
        };
        return new PixelSprite(lit ? on : off, p);
    }

    private static PixelSprite buildIronTile(Map<Character, Color> p) {
        // Indestructible riveted heavy iron vault block (cannot be slammed, burned, or vined!)
        String[] rows = {
            "kkkkkkkkkkkkkkkk",
            "kMMSSSSSSSSSSMMk",
            "kMkSssssssssSkMk",
            "kMSSSSSSSSSSSSMk",
            "kSssZZZZZZZZssSk",
            "kSsZzzzzzzzzZsSk",
            "kSsZzSSssSSzZsSk",
            "kSsZzSzzzzSzZsSk",
            "kSsZzSzzzzSzZsSk",
            "kSsZzSSssSSzZsSk",
            "kSsZzzzzzzzzZsSk",
            "kSssZZZZZZZZssSk",
            "kMzzzzzzzzzzzzMk",
            "kMkzzzzzzzzzzkMk",
            "kZZZZZZZZZZZZZZk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildVinedIronTile(Map<Character, Color> p) {
        // Riveted heavy iron vault block wrapped in the exact same lush vines as Vined Stone/Obsidian!
        String[] rows = {
            "kkGGkkkkkkkkGGkk",
            "kMggGSSSSSSGggMk",
            "kMkGgeGsssGeGkMk",
            "kMSSGeGGSGegSSMk",
            "kSssZGggGgeZssSk",
            "kSsZzGGfgGzzZsSk",
            "kSsZzGegGggzZsSk",
            "kSsGGeGzzGeGZsSk",
            "kGGggGzzzzGggGSk",
            "kGgeGSSSSSSGegGk",
            "kSGeGzzzzzzGegSk",
            "kSsGggZZZZGggzSk",
            "kMzzGgeGGzzzzzMk",
            "kMkzzfGGgeGzzkMk",
            "kZZZZZZGGgZZZZZk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMovingPlatform(Map<Character, Color> p) {
        String[] rows = {
            ".kGGGGggGGGggGGGGGGggGGGggGGGGk.",
            "kggGGGGggggGGggGGggGGggggGGGGggk",
            "keeeBBeeggeBBeeeeeeBBeeggeBBeeek",
            "kBBByBBBBBBBBBBBBBBBBBBBBBByBBBk",
            "kbbbabbbbbbbbbbbbbbbbbbbbbbabbbk",
            "ktbbbbbbttbbbbbbbbbbbbttbbbbbbtk",
            ".kkttttkuukttttttttttkuukttttkk.",
            "...kkkkuwwukkkkkkkkkkuwwukkkk...",
            ".......kuuk..........kuuk.......",
            "........kk............kk........"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildRollingBoulder(Map<Character, Color> p) {
        // Heavy carved Acorn-Stone Puzzle Ball (14x14) with visible golden stripe so spin reads cleanly!
        String[] rows = {
            "....kkkkkk....",
            "..kkSSMMSSkk..",
            ".kSSMMwwMMSSk.",
            ".kSMMSSSSyMSk.",
            "kSSMSssssySSSk",
            "kSMsszzzzysSSk",
            "kSsszyyzzssSSk",
            "kSsszyyzzsssSk",
            "kSsysssssszzSk",
            "kSSyssssszzzSk",
            ".kSsszzzzzzSk.",
            ".kSzzzzzzzzSk.",
            "..kkzzzzzzkk..",
            "....kkkkkk...."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildExtraLife(Map<Character, Color> p) {
        // Half-size 8x8 Shimmery Silver-Orb (1-UP Extra Life, 2% foe drop!)
        String[] rows = {
            "..kkkk..",
            ".kMwwMk.",
            "kMwuuMMk",
            "kMMMMSSk",
            "kMMMSSsk",
            "kMSSsszk",
            ".ksszzk.",
            "..kkkk.."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildHeartPickup(Map<Character, Color> p) {
        // Vivid Red Healing Heart dropped by defeated foes (+1 Heart)
        String[] rows = {
            "................",
            "................",
            "..kkkk....kkkk..",
            ".kRRrrk..krrRRk.",
            "kRwwrrrkkrRrrrrk",
            "kRwrrrrrrrrrrrrk",
            "krrrrrrrrrrrrrmk",
            "krrrrrrrrrrrrrmk",
            ".krrrrrrrrrrrmk.",
            "..krrrrrrrrrmk..",
            "...krrrrrrrmk...",
            "....krrrrrmk....",
            ".....krrrmk.....",
            "......krmk......",
            ".......kk.......",
            "................"
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildMiniExtraLife(Map<Character, Color> p) {
        // Mini Shimmery Silver-Orb icon for HUD & World Map Lives counter
        String[] rows = {
            "..kkk..",
            ".kMwwk.",
            "kMwMMMk",
            "kMMMSSk",
            "kMSSssk",
            ".kszzk.",
            "..kkk.."
        };
        return new PixelSprite(rows, p);
    }

    private static PixelSprite buildIronGrateTile(Map<Character, Color> p) {
        // Open riveted iron lattice: blocks heroes/mounts while letting elemental shots fly right through!
        String[] rows = {
            "kkkkkkkkkkkkkkkk",
            "kMMSSSSSSSSSSzzk",
            "kSk..kMSk..kMSzk",
            "kSk..kSzk..kSzzk",
            "kSk..kSzk..kSzzk",
            "kMkkkkMSkkkkMSzk",
            "kMMSSSSSSSSSSzzk",
            "kSk..kSzk..kSzzk",
            "kSk..kSzk..kSzzk",
            "kSk..kSzk..kSzzk",
            "kMkkkkMSkkkkMSzk",
            "kMMSSSSSSSSSSzzk",
            "kSk..kSzk..kSzzk",
            "kSk..kSzk..kSzzk",
            "kzzzzzzzzzzzzzzk",
            "kkkkkkkkkkkkkkkk"
        };
        return new PixelSprite(rows, p);
    }
}
