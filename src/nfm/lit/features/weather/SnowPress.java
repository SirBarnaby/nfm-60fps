package nfm.lit.features.weather;

import java.util.Arrays;
import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.RaceView;
import nfm.lit.features.Rgb;

/**
 * The snow the cars press down (weather, "Wheels press the snow, the body
 * only where it is lower", "Ruts and heaps in the snow are smooth"): a
 * height map over the bed, in tiles {@link #TILE} units square of
 * {@link #CELLS} by {@link #CELLS} cells, made where something presses.
 * Each corner keeps how low it was pressed and when, and the snow heaped
 * on it and when; the snowfall fills a rut in and settles a heap over
 * {@link Snow#RUT_FILLS}. The top shown is {@code min(bed, pressed +
 * filled) + heaped}. Near the eye each tile with snow pressed or heaped is
 * cut out of the bed ({@link SnowField#hole}) and drawn as a grid, each
 * triangle lit by its own slope; a short skirt under its edges closes any
 * pixel between it and the bed. Looks only: it reads the race's copy.
 */
final class SnowPress {

    /** A cell's side, units, at the snow deformation quality High: a tyre's wall spans about two cells ({@link #FLOOR_EDGE} to {@link #WALL_TOP}). */
    static final float CELL = 6F;
    static final int CELLS = 16;
    /**
     * The snow deformation quality ({@code snowdeform}: Low, Medium, High, Ultra; the owner, 2026-12-12: "a
     * snow deformation quality selection", as Forza Horizon 3 has): the cells' side, how far out the tiles are
     * drawn whole and the marks drawn flat past them, the tiles kept and those drawn whole in a frame at most.
     */
    static final String DEFORM = "snowdeform";
    /** The quality hidden runs and a new player have: High. */
    static final int HIGH = 2;
    static final float[] CELL_BY = {12F, 9F, CELL, 4F};
    static final float[] SEEN_BY = {900F, 1200F, 1600F, 2200F};
    static final float[] MARKS_BY = {2500F, 3500F, 4500F, 5500F};
    static final int[] TILES_BY = {2048, 3072, 4096, 8192};
    static final int[] SHOWN_BY = {320, 400, 480, 640};
    /** A tile's own corners: 16 by 16 (its far edges are the next tiles' first). */
    private static final int OWN = CELLS * CELLS;
    /** Its corners with the far edges: 17 by 17, for the bed's height. */
    private static final int ALL = (CELLS + 1) * (CELLS + 1);
    /**
     * Tiles kept at most at High (about 21 MB; every car presses, so 2048 lasted a few seconds of seven cars' ruts);
     * past it the one pressed longest ago that no player can see is used again.
     */
    static final int MOST_TILES = TILES_BY[HIGH];
    /**
     * With no room, the oldest this many tiles are looked through for one out of every player's sight, then as many
     * more on from where the last such search stopped ({@link #letGo}).
     */
    static final int LOOKS_FOR_UNSEEN = 256;
    /** Ticks of snowfall that fill a rut in and settle a heap. */
    static final int FILLS = Snow.RUT_FILLS;
    /** A rut's floor is flat out to this share of the tyre's half-width; its wall rises smoothly from there to the bed at {@link #WALL_TOP}. */
    static final float FLOOR_EDGE = 0.5F;
    static final float WALL_TOP = 1.9F;
    /** The snow pushed aside lies in a raised cosine from this many tyre half-widths out to {@link #HEAP_TO}. */
    static final float HEAP_FROM = 1.5F;
    static final float HEAP_TO = 3.4F;
    /** A heap stands at most this share of the bed's depth (a drift's little hill). */
    static final float HEAP_MOST = 1F / 3F;
    /** A tyre with no load presses this share of the snow under it out (a full load all of it, to the ground). */
    static final float SOFT = 0.4F;
    /** The snow pushed aside by a tyre stands this share of what it pressed out, more to the way it slides. */
    static final float HEAP_SHARE = 0.5F;
    static final float SLIDE_MORE = 1.6F;
    static final float SLIDE_LESS = 0.7F;
    /** Beside a straight run the heap holds at most this share of what a heap holds: the rest is a slide's. */
    static final float STRAIGHT = 0.6F;
    /**
     * Real ruts are never machined (the other AI, 2026-12-11: "evenly
     * machined troughs"): a rut's width wanders by this share either way over
     * {@link #WANDER} units, its walls stand softer or crisper by
     * {@link #WALL_WANDER}, its floor lies lumpy, {@link #LUMPS} units from
     * low to high over {@link #LUMP} (within the 2 units a 6-unit step the
     * rut's smoothness allows), and its lips heap in clumps from
     * {@link #CLUMPS_LEAST} to {@link #CLUMPS_LEAST} + {@link #CLUMPS_MORE}
     * of their height over {@link #CLUMP}.
     */
    static final float WIDTH_WANDER = 0.22F;
    static final float WANDER = 42F;
    static final float WALL_WANDER = 0.3F;
    static final float LUMPS = 1.5F;
    static final float LUMP = 20F;
    static final float CLUMPS_LEAST = 0.6F;
    static final float CLUMPS_MORE = 0.7F;
    static final float CLUMP = 28F;
    /**
     * A sliding tyre gathers the snow it pushes sideways and drops it ahead
     * of itself on the outside of the slide ({@link #hill}): a hill this many
     * tyre half-widths out from its middle, {@link #HILL_LONG} half-widths
     * long and {@link #HILL_WIDE} wide, which moves out with the slide and
     * stays where it ends.
     */
    static final float HILL_OUT = 2.6F;
    static final float HILL_LONG = 2.4F;
    static final float HILL_WIDE = 1.1F;
    /** A body presses the snow to this far under itself. */
    static final float BODY_UNDER = 1F;
    /**
     * The snow a body on its wheels ploughs out lies beside it in berms, as concept B's mould (the owner,
     * 2026-12-12: "the car as a model would dynamically deform the snow"): past its wall ({@link #wall}), from
     * {@link #BERM_FROM} of the wall's width out, a raised cosine {@link #BERM_WIDE} units wide, {@link #BERM_SHARE}
     * of what its side pressed out, at most {@link #BERM_MOST} of the bed's depth; and before its nose, past the wall
     * there, {@link #BOW_SHARE} of what it pressed out, out to {@link #BOW_OUT}.
     */
    static final float BERM_FROM = 0.8F;
    static final float BERM_WIDE = 36F;
    static final float BERM_SHARE = 0.5F;
    static final float BERM_MOST = 0.75F;
    static final float BOW_SHARE = 0.35F;
    static final float BOW_OUT = 30F;
    /** A mould's wall rises this many units a unit across, over at least this many cells ({@link #wall}). */
    static final float WALL_RISE = 2.5F;
    static final float WALL_CELLS = 2.5F;
    /** A body's polygon steeper than this (its normal's upward share) presses along its edges only. */
    static final float STEEP = 0.25F;
    /** At High tiles are drawn out to this far from the eye: cells of one within {@link #FINE}, of two within {@link #MID}, else of four (each as far again as {@link #SEEN_BY} has it). */
    static final float SEEN = SEEN_BY[HIGH];
    static final float FINE = 450F;
    static final float MID = 900F;
    /** Tiles drawn whole in one frame at most at High, the nearest (what they cost to draw, and each one's hole in the bed); those past them are far marks. */
    static final int MOST_SHOWN = SHOWN_BY[HIGH];
    /** At High, past {@link #SEEN} and out to this, a rut is a flat mark over the bed, in cells of four. */
    static final float MARKS_SEEN = MARKS_BY[HIGH];
    /** A cell pressed this far on the whole shows as a mark far off, the deeper the thicker. */
    static final float MARK_FROM = 2F;
    static final float MARK_COVER = 0.6F;
    /** How far a tile's skirt hangs under its edge. */
    static final float SKIRT = 3F;
    /** A face's slope shows this many times steeper in its light (the bed's facets show {@link SnowField#SHOWS} times). */
    static final float SHOWS = 3F;
    /** A corner's light is worked out from the slope over this many cells each way. */
    static final int LIGHT_REACH = 3;
    /** Snow pressed this far under the bed shows the trench's blue fully (the picture's walls and floors). */
    static final float BLUE_DEEP = 14F;
    static final float BLUE = 0.35F;
    /** A heap this high shows its top this much whiter. */
    static final float WHITER_HIGH = 6F;
    static final float WHITER = 0.25F;
    /** Less than this between the top shown and the bed is no change. */
    private static final float SAME = 0.05F;
    private static final float NONE = Float.MAX_VALUE;
    private static final float GROUND = 250F;

    private static final class Tile {
        int ix;
        int iz;
        /** The bed's height at each corner for each unit of its depth (17 by 17). */
        final float[] bed = new float[ALL];
        /** The height over the ground each own corner was pressed to, and the tick; the snow heaped on it, and the tick. */
        final float[] press = new float[OWN];
        final int[] pressed = new int[OWN];
        final float[] heap = new float[OWN];
        final int[] heaped = new int[OWN];
        /** The last tick anything changed it. */
        int last;
        /** The corners changed (0 to 16: the far edges are the next tiles' corners). */
        int i0;
        int j0;
        int i1;
        int j1;
        /**
         * Some of its own corners lie by the stage's raised road, where no hole is cut in the bed ({@link
         * SnowField#holeable}): those ({@link #offAt}) are never pressed. A whole tile by a ramp was left out until
         * 13 Dec 2026, and its uncut bed stood across the trench before it as a flat plate (the card's frames of
         * 58cfeda: up to 3 m short of the ramp's snow, with hard straight edges).
         */
        boolean off;
        boolean[] offAt;
        /** The frame ({@link #frame}) it was last drawn whole in: its hole cut out of the bed. */
        int wholeIn = -1;
        /* this frame: the cells drawn (c0..c1, r0..r1), at steps of {@code step}, and how far off */
        int c0;
        int c1;
        int r0;
        int r1;
        int step;
        float far;
        /** The tiles pressed before and after this one, in the order they were last pressed. */
        Tile older;
        Tile newer;
    }

    private final SnowField field;
    /* the sizes of the snow deformation quality set now ({@link #quality}: a change in the settings applies at once) */
    private float cell = CELL;
    private float tileSide = CELL * CELLS;
    private float seen = SEEN;
    private float fine = FINE;
    private float mid = MID;
    private float marksSeen = MARKS_SEEN;
    private int mostTiles = MOST_TILES;
    private int mostShown = MOST_SHOWN;
    private int quality = HIGH;
    /** The tiles by their place, and in the order they were last pressed: {@link #oldest} first, a tile pressed put last again. */
    private final CellMap<Tile> tiles = new CellMap<>(mostTiles);
    private Tile oldest;
    private Tile newest;
    /** Tiles let go, kept to be used again (a new tile each time a rut reaches fresh snow was garbage for the collector). */
    private Tile spare;
    private int now;
    private float deep = 1F;
    /* this frame's tiles to draw, the farthest first, and those far off drawn as marks; frames counted */
    private int frame;
    private Tile[] shown = new Tile[64];
    private int showing;
    private Tile[] farTiles = new Tile[64];
    private int fars;
    /* the tiles near enough to draw whole, before the nearest are picked */
    private Tile[] nearTiles = new Tile[64];
    /** Drawn in the last frame, for the checks: tiles, their faces, faces turned from the eye left out, far marks. */
    int drawnTiles;
    int drawnFaces;
    int turnedAway;
    int drawnMarks;

    SnowPress(SnowField field) {
        this.field = field;
    }

    /**
     * The snow deformation quality {@code q} (0 Low to 3 Ultra): the cells' size and how far out tiles and marks
     * are drawn. A change lets go of the snow pressed so far (its cells were another size).
     */
    void quality(int q) {
        q = Math.max(0, Math.min(CELL_BY.length - 1, q));
        if (q == quality) {
            return;
        }
        quality = q;
        cell = CELL_BY[q];
        tileSide = cell * CELLS;
        seen = SEEN_BY[q];
        fine = FINE * seen / SEEN;
        mid = MID * seen / SEEN;
        marksSeen = MARKS_BY[q];
        mostTiles = TILES_BY[q];
        mostShown = SHOWN_BY[q];
        clear();
        spare = null;
    }

    /** A cell's side at this quality, units. */
    float cell() {
        return cell;
    }

    /** How far out tiles are drawn whole, and marks flat past them, at this quality. */
    float seen() {
        return seen;
    }

    float marksSeen() {
        return marksSeen;
    }

    /** No snow pressed. */
    void clear() {
        tiles.clear();
        oldest = newest = hand = null;
        players = 0;
        showing = 0;
        lids = 0;
    }

    /** Tiles holding pressed or heaped snow. */
    int tiles() {
        return tiles.size();
    }

    /** Where each player's car is this tick: the tiles round one are the last let go when there is no room. */
    private final float[] playerX = new float[4];
    private final float[] playerZ = new float[4];
    private int players;

    /** The first {@code humans} cars of {@code r} are the players'. */
    void players(RaceView r, int humans) {
        players = Math.min(humans, playerX.length);
        for (int h = 0; h < players; h++) {
            playerX[h] = r.x[h];
            playerZ[h] = r.z[h];
        }
    }

    /** True if {@code (x, z)} lies within {@code within} of a player's car. */
    boolean near(float x, float z, float within) {
        return fromPlayers(x, z) < within * within;
    }

    /** How far {@code (x, z)} lies from the nearest player's car, squared (with no player, as far as can be). */
    private float fromPlayers(float x, float z) {
        float least = Float.MAX_VALUE;
        for (int h = 0; h < players; h++) {
            float dx = x - playerX[h];
            float dz = z - playerZ[h];
            least = Math.min(least, dx * dx + dz * dz);
        }
        return least;
    }

    /** One tick at {@code tick}, the bed {@code deepNow} deep: tiles filled in and settled are let go. */
    void tick(int tick, float deepNow) {
        now = tick;
        deep = deepNow;
        lids = 0;
        if (tick % 19 == 0) {
            // the tiles lie in the order they were last pressed: the filled ones come first
            while (oldest != null && now - oldest.last > FILLS) {
                drop(oldest);
            }
        }
    }

    private static long key(int ix, int iz) {
        return CellMap.key(ix, iz);
    }

    /** {@code t} becomes the tile pressed last. */
    private void last(Tile t) {
        t.older = newest;
        t.newer = null;
        if (newest == null) {
            oldest = t;
        } else {
            newest.newer = t;
        }
        newest = t;
    }

    private void unlink(Tile t) {
        if (hand == t) {
            hand = t.newer;
        }
        if (t.older == null) {
            oldest = t.newer;
        } else {
            t.older.newer = t.newer;
        }
        if (t.newer == null) {
            newest = t.older;
        } else {
            t.newer.older = t.older;
        }
        t.older = t.newer = null;
    }

    private void drop(Tile t) {
        unlink(t);
        tiles.remove(key(t.ix, t.iz));
        t.newer = spare;
        spare = t;
    }

    /** For the checks: lets the tile holding {@code (x, z)} go, as the cap lets one go. */
    void forget(float x, float z) {
        Tile t = tile(Math.floorDiv((int) Math.floor(x / cell), CELLS), Math.floorDiv((int) Math.floor(z / cell), CELLS));
        if (t != null) {
            drop(t);
        }
    }

    /** The side of a tile at the quality set now. */
    float tileSide() {
        return tileSide;
    }

    private Tile tile(int ix, int iz) {
        return tiles.get(key(ix, iz));
    }

    /** Where the last search for a tile to let go stopped (null: at the oldest); the next goes on from there. */
    private Tile hand;

    /**
     * The tile to let go when there is no room: of the oldest {@link #LOOKS_FOR_UNSEEN}, the one pressed longest ago
     * that no player can see; else of as many more on from where the last search stopped (the first time from where
     * this one did, and round to the oldest again), the first no player sees; else, of all those looked at, the one farthest from every player. Looking at
     * the oldest alone let go of tiles in sight: seven cars fill the cap in seconds (6 on Ultra, 16 on High), and once
     * a player is held up the oldest all lie round them while the far tiles the others pressed since lie newer (the
     * card's played frames of d97f00b: a flat plate across the trench behind the car, a trench gone in view on Ultra).
     */
    private Tile letGo() {
        Tile farthest = oldest;
        float most = -1F;
        Tile o = oldest;
        for (int looked = 0; looked < 2 * LOOKS_FOR_UNSEEN; looked++) {
            if (looked == LOOKS_FOR_UNSEEN && hand != null) {
                o = hand;
            }
            if (o == null) {
                o = oldest;
            }
            float away = fromPlayers((o.ix + 0.5F) * tileSide, (o.iz + 0.5F) * tileSide);
            if (away > marksSeen * marksSeen) {
                if (looked >= LOOKS_FOR_UNSEEN) {
                    hand = o.newer;
                }
                return o;
            }
            if (away > most) {
                most = away;
                farthest = o;
            }
            o = o.newer;
        }
        hand = o;
        return farthest;
    }

    /** Tile {@code (ix, iz)}, made if it is not there. */
    private Tile make(int ix, int iz) {
        long k = key(ix, iz);
        Tile t = tiles.get(k);
        if (t != null) {
            return t;
        }
        if (tiles.size() >= mostTiles) {
            drop(letGo());
        }
        if (spare != null) {
            t = spare;
            spare = t.newer;
            t.newer = null;
        } else {
            t = new Tile();
        }
        t.ix = ix;
        t.iz = iz;
        t.last = now;
        t.i0 = t.j0 = Integer.MAX_VALUE;
        t.i1 = t.j1 = -1;
        Arrays.fill(t.press, NONE);
        Arrays.fill(t.heap, 0F);
        float x0 = ix * tileSide;
        float z0 = iz * tileSide;
        t.off = field.bumpNear(x0, z0, tileSide);
        if (t.off) {
            if (t.offAt == null) {
                t.offAt = new boolean[CELLS * CELLS];
            }
            t.off = false;
            for (int j = 0; j < CELLS; j++) {
                for (int i = 0; i < CELLS; i++) {
                    boolean off = !field.holeable(x0 + i * cell, z0 + j * cell);
                    t.offAt[j * CELLS + i] = off;
                    t.off |= off;
                }
            }
        }
        field.perDeep(x0, z0, cell, CELLS + 1, t.bed);
        tiles.put(k, t);
        last(t);
        return t;
    }

    /* ------------------------------------------------------------ heights */

    /** The bed's height at own corner {@code k} = (i, j) of {@code t}. */
    private float bed(Tile t, int i, int j) {
        return t.bed[j * (CELLS + 1) + i] * deep;
    }

    /** How high own corner {@code k} of {@code t} stands pressed, filled in since, over a bed {@code bed} high (no heap). */
    private float pressedTop(Tile t, int k, float bed) {
        float p = t.press[k];
        if (p >= bed) {
            return bed;
        }
        int age = now - t.pressed[k];
        return age >= FILLS ? bed : p + (bed - p) * Math.max(0, age) / FILLS;
    }

    private float heapNow(Tile t, int k) {
        float h = t.heap[k];
        if (h <= 0F) {
            return 0F;
        }
        int age = now - t.heaped[k];
        return age >= FILLS ? 0F : h * (1F - Math.max(0, age) / (float) FILLS);
    }

    /** The top shown at corner (i, j), 0 to 16, of {@code t}, over the ground: a far edge's from the next tile, or the bed. */
    private float top(Tile t, Tile nx, Tile nz, Tile nxz, int i, int j) {
        float bed = bed(t, i, j);
        Tile o = t;
        int oi = i;
        int oj = j;
        if (i == CELLS && j == CELLS) {
            o = nxz;
            oi = 0;
            oj = 0;
        } else if (i == CELLS) {
            o = nx;
            oi = 0;
        } else if (j == CELLS) {
            o = nz;
            oj = 0;
        }
        if (o == null) {
            return bed;
        }
        int k = oj * CELLS + oi;
        return pressedTop(o, k, bed) + heapNow(o, k);
    }

    /**
     * How high the snow's top stands over the ground at {@code (x, z)}, the
     * bed standing {@code bed} there: lower in a rut, higher on a heap.
     */
    float top(float x, float z, float bed) {
        if (tiles.isEmpty()) {
            return bed;
        }
        float gx = x / cell;
        float gz = z / cell;
        int ci = (int) Math.floor(gx);
        int cj = (int) Math.floor(gz);
        int ix = Math.floorDiv(ci, CELLS);
        int iz = Math.floorDiv(cj, CELLS);
        Tile t = tile(ix, iz);
        if (t == null) {
            return bed; // nothing pressed at this cell's own corners (a far edge's rut is left out)
        }
        int i = ci - ix * CELLS;
        int j = cj - iz * CELLS;
        float u = gx - ci;
        float w = gz - cj;
        Tile nx = tile(ix + 1, iz);
        Tile nz = tile(ix, iz + 1);
        Tile nxz = tile(ix + 1, iz + 1);
        // the change from the bed at the cell's corners, laid on the bed here
        float d00 = top(t, nx, nz, nxz, i, j) - bed(t, i, j);
        float d10 = top(t, nx, nz, nxz, i + 1, j) - bed(t, i + 1, j);
        float d01 = top(t, nx, nz, nxz, i, j + 1) - bed(t, i, j + 1);
        float d11 = top(t, nx, nz, nxz, i + 1, j + 1) - bed(t, i + 1, j + 1);
        float d = d00 + (d10 - d00) * u + (d01 - d00) * w + (d00 - d10 - d01 + d11) * u * w;
        return Math.max(0F, bed + d);
    }

    /** The bed's height at {@code (x, z)} as a tile has it (between its corners); NaN where no tile is. */
    private float bedAt(float x, float z) {
        float gx = x / cell;
        float gz = z / cell;
        int ci = (int) Math.floor(gx);
        int cj = (int) Math.floor(gz);
        int ix = Math.floorDiv(ci, CELLS);
        int iz = Math.floorDiv(cj, CELLS);
        Tile t = tile(ix, iz);
        if (t == null) {
            return Float.NaN;
        }
        int i = ci - ix * CELLS;
        int j = cj - iz * CELLS;
        float u = gx - ci;
        float w = gz - cj;
        float b00 = bed(t, i, j);
        float b10 = bed(t, i + 1, j);
        float b01 = bed(t, i, j + 1);
        float b11 = bed(t, i + 1, j + 1);
        return b00 + (b10 - b00) * u + (b01 - b00) * w + (b00 - b10 - b01 + b11) * u * w;
    }

    /* ------------------------------------------------------------ pressing */

    /** Own corner (i, j) of {@code t} changed: the tile and, for a corner on its near edges, the tiles that share it. */
    private void changed(Tile t, int i, int j) {
        grow(t, i, j);
        if (i == 0) {
            grow(make(t.ix - 1, t.iz), CELLS, j);
        }
        if (j == 0) {
            grow(make(t.ix, t.iz - 1), i, CELLS);
        }
        if (i == 0 && j == 0) {
            grow(make(t.ix - 1, t.iz - 1), CELLS, CELLS);
        }
    }

    private void grow(Tile t, int i, int j) {
        if (t.last != now) {
            t.last = now;
            unlink(t); // pressed last
            last(t);
        }
        t.i0 = Math.min(t.i0, i);
        t.i1 = Math.max(t.i1, i);
        t.j0 = Math.min(t.j0, j);
        t.j1 = Math.max(t.j1, j);
    }

    /** Presses own corner {@code k} = (i, j) of {@code t} down to {@code h} over the ground, if lower than it stands; a heap on it goes. */
    private void pressTo(Tile t, int i, int j, float h) {
        int k = j * CELLS + i;
        float bed = bed(t, i, j);
        float top = pressedTop(t, k, bed);
        h = Math.max(0F, h);
        if (h < top - SAME) {
            t.press[k] = h;
            t.pressed[k] = now;
            t.heap[k] = 0F;
            changed(t, i, j);
        } else if (h < top + heapNow(t, k) - SAME && t.heap[k] > 0F) {
            t.heap[k] = Math.max(0F, h - top);
            t.heaped[k] = now;
            changed(t, i, j);
        }
    }

    /** Heaps own corner (i, j) of {@code t} to {@code h} over the snow, if it stands lower and is not pressed. */
    private void heapTo(Tile t, int i, int j, float h) {
        heapTo(t, i, j, h, HEAP_MOST);
    }

    /** As {@link #heapTo(Tile, int, int, float)}, to at most {@code most} of the bed's depth. */
    private void heapTo(Tile t, int i, int j, float h, float most) {
        int k = j * CELLS + i;
        float bed = bed(t, i, j);
        if (pressedTop(t, k, bed) < bed - SAME) {
            return; // a rut: the snow pushed aside does not fall back into it
        }
        h = Math.min(h, deep * most);
        if (h > heapNow(t, k) + SAME) {
            t.heap[k] = h;
            t.heaped[k] = now;
            changed(t, i, j);
        }
    }

    /** Calls {@code at} for every corner from (gx0, gz0) to (gx1, gz1), with its tile and its place in it. */
    private interface Corner {
        void at(Tile t, int i, int j, float x, float z);
    }

    /* what each step along a steep side's edges presses to ({@link #body}): one Corner made once, not one a step */
    private float pressH;
    private final Corner pressToH = (t, i, j, x, z) -> pressTo(t, i, j, pressH);

    private void corners(float x0, float z0, float x1, float z1, Corner at) {
        corners(x0, z0, x1, z1, 0F, 0F, 0F, 0F, Float.MAX_VALUE, at);
    }

    /**
     * As {@link #corners(float, float, float, float, Corner)}, tile by tile, leaving out (and not making) a tile
     * none of whose corners comes within {@code reach} of the line from {@code (ax, az)} to {@code (bx, bz)}.
     */
    private void corners(float x0, float z0, float x1, float z1, float ax, float az, float bx, float bz, float reach,
            Corner at) {
        int gx0 = (int) Math.ceil(x0 / cell);
        int gx1 = (int) Math.floor(x1 / cell);
        int gz0 = (int) Math.ceil(z0 / cell);
        int gz1 = (int) Math.floor(z1 / cell);
        for (int iz = Math.floorDiv(gz0, CELLS); iz <= Math.floorDiv(gz1, CELLS); iz++) {
            int fromZ = Math.max(gz0, iz * CELLS);
            int toZ = Math.min(gz1, iz * CELLS + CELLS - 1);
            for (int ix = Math.floorDiv(gx0, CELLS); ix <= Math.floorDiv(gx1, CELLS); ix++) {
                int fromX = Math.max(gx0, ix * CELLS);
                int toX = Math.min(gx1, ix * CELLS + CELLS - 1);
                if (reach < Float.MAX_VALUE) {
                    // the corners' middle, and how far from it the farthest lies
                    float cx = (fromX + toX) * cell * 0.5F;
                    float cz = (fromZ + toZ) * cell * 0.5F;
                    float spread = (float) Math.hypot((toX - fromX) * cell * 0.5F, (toZ - fromZ) * cell * 0.5F);
                    if (fromLine(cx, cz, ax, az, bx, bz) > reach + spread) {
                        continue;
                    }
                }
                Tile t = make(ix, iz);
                for (int gz = fromZ; gz <= toZ; gz++) {
                    for (int gx = fromX; gx <= toX; gx++) {
                        int i = gx - ix * CELLS;
                        int j = gz - iz * CELLS;
                        if (!t.off || !t.offAt[j * CELLS + i]) {
                            at.at(t, i, j, gx * cell, gz * cell);
                        }
                    }
                }
            }
        }
    }

    /** How far {@code (x, z)} lies from the line from {@code (ax, az)} to {@code (bx, bz)}. */
    private static float fromLine(float x, float z, float ax, float az, float bx, float bz) {
        float dx = bx - ax;
        float dz = bz - az;
        float len2 = dx * dx + dz * dz;
        float s = len2 < 1e-3F ? 0F : Math.max(0F, Math.min(1F, ((x - ax) * dx + (z - az) * dz) / len2));
        return (float) Math.hypot(x - (ax + dx * s), z - (az + dz * s));
    }

    /**
     * A tyre {@code half} wide each side rolls from {@code (x0, z0)} to
     * {@code (x1, z1)}: a floor at {@code floor0} to {@code floor1} over the
     * ground along it, walls rising smoothly to the bed, and the snow it
     * pushed aside heaped {@code heapRight} high on its right ({@code
     * (rightX, rightZ)}) and {@code heapLeft} on its left.
     */
    void wheel(float x0, float z0, float x1, float z1, float half, float floor0, float floor1, float heapRight,
            float heapLeft, float rightX, float rightZ) {
        float reach = half * HEAP_TO * (1F + WIDTH_WANDER);
        float ax = x1 - x0;
        float az = z1 - z0;
        float len2 = ax * ax + az * az;
        corners(Math.min(x0, x1) - reach, Math.min(z0, z1) - reach, Math.max(x0, x1) + reach,
                Math.max(z0, z1) + reach, x0, z0, x1, z1, reach, (t, i, j, x, z) -> {
                    float s = len2 < 1e-3F ? 0F : Math.max(0F, Math.min(1F, ((x - x0) * ax + (z - z0) * az) / len2));
                    float dx = x - (x0 + ax * s);
                    float dz = z - (z0 + az * s);
                    float d2 = dx * dx + dz * dz;
                    if (d2 >= reach * reach) {
                        return; // past the widest a lip reaches
                    }
                    // how far out, in tyre half-widths: the rut wanders wider and narrower along its way
                    float u = (float) Math.sqrt(d2) / (half * wander(x, z, WIDTH_WANDER, 1));
                    float wallTop = WALL_TOP * wander(x, z, WALL_WANDER, 2);
                    if (u < wallTop) {
                        float floor = floor0 + (floor1 - floor0) * s + LUMPS * (lumps(x, z, LUMP, 3) - 0.5F);
                        float wall = smooth((u - FLOOR_EDGE) / (wallTop - FLOOR_EDGE));
                        float bed = bed(t, i, j);
                        pressTo(t, i, j, Math.min(bed, floor) + Math.max(0F, bed - floor) * wall);
                    }
                    if (u > HEAP_FROM && u < HEAP_TO) {
                        float side = dx * rightX + dz * rightZ >= 0F ? heapRight : heapLeft;
                        float c = raised(u - HEAP_FROM, HEAP_TO - HEAP_FROM);
                        float h = side * c * clumps(x, z, 4);
                        if (h > SAME) {
                            heapTo(t, i, j, h);
                        }
                    }
                });
    }

    /**
     * A sliding tyre's gathered snow, {@code high} over the snow at most,
     * dropped as a hill about {@code (x, z)}, long along {@code (alongX,
     * alongZ)} (the car's way) and lumpy: a tyre {@code half} wide each side.
     */
    void hill(float x, float z, float alongX, float alongZ, float half, float high) {
        float l = half * HILL_LONG;
        float w = half * HILL_WIDE;
        float reach = Math.max(l, w);
        corners(x - reach, z - reach, x + reach, z + reach, (t, i, j, cx, cz) -> {
            float dx = cx - x;
            float dz = cz - z;
            float a = (dx * alongX + dz * alongZ) / l;
            float b = (dx * alongZ - dz * alongX) / w;
            float e = a * a + b * b;
            if (e < 1F) {
                float round = 1F - e;
                float h = high * round * (float) Math.sqrt(round) * clumps(cx, cz, 5);
                if (h > SAME) {
                    heapTo(t, i, j, h);
                }
            }
        });
    }

    /** Smooth lumps over the snow, 0 to 1, a new value every {@code size} units each way ({@code seed} picks which). */
    static float lumps(float x, float z, float size, int seed) {
        float u = x / size;
        float v = z / size;
        int i = (int) Math.floor(u);
        int j = (int) Math.floor(v);
        float fu = smooth(u - i);
        float fv = smooth(v - j);
        float h00 = Fall.hash(i, j, 90 + seed);
        float h10 = Fall.hash(i + 1, j, 90 + seed);
        float h01 = Fall.hash(i, j + 1, 90 + seed);
        float h11 = Fall.hash(i + 1, j + 1, 90 + seed);
        float top = h00 + (h10 - h00) * fu;
        float bottom = h01 + (h11 - h01) * fu;
        return top + (bottom - top) * fv;
    }

    /** 1, made {@code share} more or less by the lumps over {@link #WANDER} at {@code (x, z)}. */
    private static float wander(float x, float z, float share, int seed) {
        return 1F + share * (2F * lumps(x, z, WANDER, seed) - 1F);
    }

    /** How much of a heap stands at {@code (x, z)}: its clumps over {@link #CLUMP}. */
    private static float clumps(float x, float z, int seed) {
        return CLUMPS_LEAST + CLUMPS_MORE * lumps(x, z, CLUMP, seed);
    }

    /** A raised cosine {@code width} wide, 0 at {@code off} 0 and {@code width}, 1 halfway. */
    private static float raised(float off, float width) {
        return (float) (0.5 * (1.0 - Math.cos(2.0 * Math.PI * off / width)));
    }

    static float smooth(float t) {
        float c = Math.max(0F, Math.min(1F, t));
        return c * c * (3F - 2F * c);
    }

    /**
     * A body's polygon through {@code (x[k], y[k], z[k])} (in the world, y
     * down) presses the snow under it to {@link #BODY_UNDER} under itself
     * wherever it lies lower than the snow: a level or sloped face over its
     * whole shape, a steep one (a side) along its edges.
     */
    void body(float[] x, float[] y, float[] z, int n) {
        if (n < 3) {
            return;
        }
        float nx = 0F;
        float ny = 0F;
        float nz = 0F;
        float cx = 0F;
        float cy = 0F;
        float cz = 0F;
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            int q = k + 1 == n ? 0 : k + 1;
            nx += (y[k] - y[q]) * (z[k] + z[q]);
            ny += (z[k] - z[q]) * (x[k] + x[q]);
            nz += (x[k] - x[q]) * (y[k] + y[q]);
            cx += x[k] / n;
            cy += y[k] / n;
            cz += z[k] / n;
            minX = Math.min(minX, x[k]);
            maxX = Math.max(maxX, x[k]);
            minZ = Math.min(minZ, z[k]);
            maxZ = Math.max(maxZ, z[k]);
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-3F) {
            return;
        }
        if (Math.abs(ny) > STEEP * len) {
            float fnx = nx;
            float fny = ny;
            float fnz = nz;
            float fcx = cx;
            float fcy = cy;
            float fcz = cz;
            corners(minX, minZ, maxX, maxZ, (t, i, j, px, pz) -> {
                if (inside(x, z, n, px, pz)) {
                    float wy = fcy - (fnx * (px - fcx) + fnz * (pz - fcz)) / fny;
                    pressTo(t, i, j, GROUND - wy - BODY_UNDER);
                }
            });
            return;
        }
        // a side: along its edges, each point pressing the corners about it
        for (int k = 0; k < n; k++) {
            int q = k + 1 == n ? 0 : k + 1;
            float ex = x[q] - x[k];
            float ey = y[q] - y[k];
            float ez = z[q] - z[k];
            int steps = 1 + (int) (Math.sqrt(ex * ex + ez * ez) / (cell * 0.5F));
            for (int s = 0; s <= steps; s++) {
                float f = s / (float) steps;
                float px = x[k] + ex * f;
                float py = y[k] + ey * f;
                float pz = z[k] + ez * f;
                pressH = GROUND - py - BODY_UNDER;
                corners(px - cell * 0.5F, pz - cell * 0.5F, px + cell * 0.5F, pz + cell * 0.5F, pressToH);
            }
        }
    }

    /**
     * A body standing on its wheels moves from {@code (x0, z0)} to {@code (x1,
     * z1)} (its middle), heading {@code (hx, hz)}, its right {@code (ax, az)},
     * reaching from {@code back} to {@code front} along itself: across it the
     * snow is pressed to {@code h[b]} over the ground ({@link #BODY_UNDER}
     * under the lowest the body reaches at {@code lat0 + b * step} across it,
     * anywhere along it; NaN where nothing of it is), so a body sweeps one
     * smooth floor along its way, as a wheel does; the snow it presses out
     * lies in berms beside it and before its leading end ({@link #BERM_SHARE}).
     */
    void plough(float x0, float z0, float x1, float z1, float hx, float hz, float ax, float az, float back,
            float front, float[] h, float lat0, float step, int bins) {
        // its two sides' bins (the first and last it has), and the way it goes: forwards or back
        int left = 0;
        while (left < bins && Float.isNaN(h[left])) {
            left++;
        }
        int right = bins - 1;
        while (right >= 0 && Float.isNaN(h[right])) {
            right--;
        }
        if (left > right) {
            return;
        }
        final int first = left;
        final int last = right;
        float widest = wall(SnowField.highest(deep));
        float lat1 = lat0 + step * (bins - 1);
        float reach = Math.max(Math.max(-back, front) + widest + BOW_OUT,
                Math.max(-lat0, lat1) + widest * BERM_FROM + BERM_WIDE);
        float px = x1 - x0;
        float pz = z1 - z0;
        float len2 = px * px + pz * pz;
        boolean forwards = px * hx + pz * hz >= 0F;
        corners(Math.min(x0, x1) - reach, Math.min(z0, z1) - reach, Math.max(x0, x1) + reach,
                Math.max(z0, z1) + reach, x0, z0, x1, z1, reach * 1.42F, (t, i, j, x, z) -> {
                    float s = len2 < 1e-3F ? 0F : Math.max(0F, Math.min(1F, ((x - x0) * px + (z - z0) * pz) / len2));
                    float dx = x - (x0 + px * s);
                    float dz = z - (z0 + pz * s);
                    float along = dx * hx + dz * hz;
                    float lat = dx * ax + dz * az;
                    float f = (lat - lat0) / step;
                    if (along >= back && along <= front && f >= 0F && f <= bins - 1) {
                        int b = Math.min(bins - 2, (int) f);
                        float w = f - b;
                        float h0 = h[b];
                        float h1 = h[b + 1];
                        float at = Float.isNaN(h0) ? h1 : Float.isNaN(h1) ? h0 : h0 + (h1 - h0) * w;
                        if (!Float.isNaN(at)) {
                            pressTo(t, i, j, at);
                        }
                        return;
                    }
                    float bed = bed(t, i, j);
                    // beside it: a wall up from its side to the snow, crisp but smooth however it crosses the
                    // cells, and past its top a berm of what its side pressed out
                    if (along >= back && along <= front) {
                        float out = lat < lat0 ? lat0 + first * step - lat : lat - (lat0 + last * step);
                        float side = lat < lat0 ? h[first] : h[last];
                        if (bed > side) {
                            float wide = wall(bed - side);
                            if (out < wide) {
                                pressTo(t, i, j, side + (bed - side) * smooth(out / wide));
                            }
                            float from = wide * BERM_FROM;
                            if (out > from && out < from + BERM_WIDE) {
                                float c = raised(out - from, BERM_WIDE);
                                float high = BERM_SHARE * (bed - side) * c * clumps(x, z, 6);
                                if (high > SAME) {
                                    heapTo(t, i, j, high, BERM_MOST);
                                }
                            }
                        }
                        return;
                    }
                    // past its ends: a wall up from its underside there, and before its leading end a bow of what it
                    // pressed out
                    if (f < 0F || f > bins - 1) {
                        return;
                    }
                    float under = h[Math.max(first, Math.min(last, Math.round(f)))];
                    if (Float.isNaN(under) || bed <= under) {
                        return;
                    }
                    float wide = wall(bed - under);
                    float past = along > front ? along - front : back - along;
                    if (past < wide) {
                        pressTo(t, i, j, under + (bed - under) * smooth(past / wide));
                    }
                    float ahead = (forwards ? along - front : back - along) - wide * BERM_FROM;
                    if (ahead > 0F && ahead < BOW_OUT) {
                        float c = (float) Math.sin(Math.PI * ahead / BOW_OUT);
                        float high = BOW_SHARE * (bed - under) * c * clumps(x, z, 7);
                        if (high > SAME) {
                            heapTo(t, i, j, high, BERM_MOST);
                        }
                    }
                });
    }

    /**
     * How wide the wall of a body's mould is, from its floor up {@code rise} to the snow: {@link #WALL_RISE} units up
     * a unit across, but over at least {@link #WALL_CELLS} cells, so its foot and top run smooth across the cells.
     */
    private float wall(float rise) {
        return Math.max(WALL_CELLS * cell, rise / WALL_RISE);
    }

    /** True if {@code (px, pz)} lies inside the polygon through {@code (x[k], z[k])}, k below n, seen from above. */
    private static boolean inside(float[] x, float[] z, int n, float px, float pz) {
        boolean in = false;
        for (int k = 0, q = n - 1; k < n; q = k++) {
            if ((z[k] > pz) != (z[q] > pz) && px < (x[q] - x[k]) * (pz - z[k]) / (z[q] - z[k]) + x[k]) {
                in = !in;
            }
        }
        return in;
    }

    /** The snow within {@code r} of {@code (x, z)} is thrown out and lies fresh again (a blast). */
    void sweep(float x, float z, float r) {
        for (Tile t = oldest; t != null; t = t.newer) {
            for (int j = 0; j < CELLS; j++) {
                for (int i = 0; i < CELLS; i++) {
                    float dx = t.ix * tileSide + i * cell - x;
                    float dz = t.iz * tileSide + j * cell - z;
                    if (dx * dx + dz * dz < r * r) {
                        t.press[j * CELLS + i] = NONE;
                        t.heap[j * CELLS + i] = 0F;
                    }
                }
            }
        }
    }

    /* ------------------------------------------------------------ lids */

    /** Room for this many lids a tick: one at each pressing car's leading end. */
    static final int LIDS = 16;
    /**
     * A lid lies on the snow as it was before the car pressed ahead, an older trench under it still a trench and
     * the bed's facets still standing, and only where the car changed it (the card's played frames, 2026-12-12: a
     * flat light plate across the trench behind a car, one quad at the bed's height): cut into this many pieces
     * across (narrower than a rut, so none lies between two corners), and along into one for each {@link #LID_ROW}
     * of the way it moves, at most {@link #LID_ROWS}.
     */
    static final int LID_ACROSS = 16;
    static final int LID_ROWS = 10;
    static final float LID_ROW = 15F;
    private static final int LID_CORNERS = (LID_ACROSS + 1) * (LID_ROWS + 1);
    /** A piece of lid whose corners the car changed less than this is left out: the snow there shows as it was. */
    static final float LID_SAME = 0.25F;
    /** Taller than any bed: the change at a point is the top over this less this (no top clamped at the ground). */
    private static final float OVER_ALL = 1000F;
    /** Each lid's ends and its move a tick: ax, az, bx, bz, vx, vz. */
    private static final int LID = 6;
    private final float[] lid = new float[LIDS * LID];
    private final int[] lidRows = new int[LIDS];
    /** Each lid's corners' change from the bed (below it pressed, above it heaped), far row first. */
    private final float[] lidChange = new float[LIDS * LID_CORNERS];
    private int lids;

    /**
     * Car's leading end runs from {@code (ax, az)}-{@code (bx, bz)} now to
     * there plus {@code (vx, vz)} by the next tick, and the snow ahead of it
     * is about to be pressed (so the ruts reach the wheels in every frame
     * between ticks): until the car gets there it is covered by a lid, the
     * snow there as it is now, whose near edge moves on with the car. Kept by
     * {@link #keepLid} once the car has pressed ahead.
     */
    void lidFrom(float ax, float az, float bx, float bz, float vx, float vz) {
        if (lids == LIDS) {
            return;
        }
        int at = lids * LID;
        lid[at] = ax;
        lid[at + 1] = az;
        lid[at + 2] = bx;
        lid[at + 3] = bz;
        lid[at + 4] = vx;
        lid[at + 5] = vz;
        int rows = Math.max(1, Math.min(LID_ROWS, (int) Math.ceil(Math.sqrt(vx * vx + vz * vz) / LID_ROW)));
        lidRows[lids] = rows;
        for (int k = 0; k <= rows; k++) {
            for (int i = 0; i <= LID_ACROSS; i++) {
                lidChange[lids * LID_CORNERS + k * (LID_ACROSS + 1) + i] = changeAt(lidX(lids, i, k), lidZ(lids, i, k));
            }
        }
    }

    /** How much the snow at {@code (x, z)} was pressed (below 0) or heaped (above) from the bed. */
    private float changeAt(float x, float z) {
        return top(x, z, OVER_ALL) - OVER_ALL;
    }

    /** The lid last taken by {@link #lidFrom} is drawn this tick. */
    void keepLid() {
        lids = Math.min(LIDS, lids + 1);
    }

    /** Where corner {@code i} across, row {@code k} (0 the far one, where the end will be) of lid {@code n} lies. */
    private float lidX(int n, int i, int k) {
        int at = n * LID;
        return lid[at] + (lid[at + 2] - lid[at]) * i / LID_ACROSS + lid[at + 4] * (1F - k / (float) lidRows[n]);
    }

    private float lidZ(int n, int i, int k) {
        int at = n * LID;
        return lid[at + 1] + (lid[at + 3] - lid[at + 1]) * i / LID_ACROSS + lid[at + 5] * (1F - k / (float) lidRows[n]);
    }

    /* ------------------------------------------------------------ drawing */

    private float eyeX;
    private float eyeZ;

    /**
     * Picks the tiles to draw this frame, as {@code eye} sees it, and cuts
     * each one's cells out of the bed (before the bed is drawn).
     */
    void holes(Ahead eye) {
        frame++;
        showing = 0;
        fars = 0;
        drawnTiles = 0;
        drawnFaces = 0;
        turnedAway = 0;
        drawnMarks = 0;
        eyeX = eye.eyeX;
        eyeZ = eye.eyeZ;
        if (tiles.isEmpty()) {
            return;
        }
        float lx = eye.look[0];
        float lz = eye.look[2];
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        lx = ll > 1e-3F ? lx / ll : 0F;
        lz = ll > 1e-3F ? lz / ll : 0F;
        int near = 0;
        for (Tile t = oldest; t != null; t = t.newer) {
            if (t.i1 < 0) {
                continue;
            }
            float mx = (t.ix + 0.5F) * tileSide - eyeX;
            float mz = (t.iz + 0.5F) * tileSide - eyeZ;
            float far2 = mx * mx + mz * mz;
            if (far2 > marksSeen * marksSeen || mx * lx + mz * lz < -tileSide * 1.5F
                    || Craters.SEEN.near((t.ix + 0.5F) * tileSide, (t.iz + 0.5F) * tileSide, tileSide)) {
                continue;
            }
            float far = (float) Math.sqrt(far2);
            t.far = far;
            if (far > seen) {
                farMark(t);
                continue;
            }
            if (near == nearTiles.length) {
                nearTiles = Arrays.copyOf(nearTiles, near * 2);
            }
            nearTiles[near++] = t;
        }
        // the nearest first, so that the holes (and the budget) go to what is seen best
        Arrays.sort(nearTiles, 0, near, (a, b) -> Float.compare(a.far, b.far));
        for (int n = 0; n < near; n++) {
            Tile t = nearTiles[n];
            nearTiles[n] = null;
            if (showing == mostShown || !cut(t)) {
                farMark(t); // no room for it whole: a flat mark over the bed, as far off
                continue;
            }
            if (showing == shown.length) {
                shown = Arrays.copyOf(shown, showing * 2);
            }
            t.wholeIn = frame;
            shown[showing++] = t;
        }
        // shown runs nearest first: draw() takes it from the end
    }

    /** Draws {@code t} as a flat mark over the bed this frame. */
    private void farMark(Tile t) {
        if (fars == farTiles.length) {
            farTiles = Arrays.copyOf(farTiles, fars * 2);
        }
        farTiles[fars++] = t;
    }

    /** Picks the cells of {@code t} to draw, by how far off it is, and cuts them out of the bed: false if the bed has no room for the hole. */
    private boolean cut(Tile t) {
        int step = t.far < fine ? 1 : t.far < mid ? 2 : 4;
        t.step = step;
        t.c0 = Math.max(0, t.i0 - 1) / step * step;
        t.r0 = Math.max(0, t.j0 - 1) / step * step;
        t.c1 = Math.min(CELLS, (Math.min(CELLS - 1, t.i1) / step + 1) * step) - 1;
        t.r1 = Math.min(CELLS, (Math.min(CELLS - 1, t.j1) / step + 1) * step) - 1;
        float x0 = t.ix * tileSide + t.c0 * cell;
        float x1 = t.ix * tileSide + (t.c1 + 1) * cell;
        float z0 = t.iz * tileSide + t.r0 * cell;
        float z1 = t.iz * tileSide + (t.r1 + 1) * cell;
        hx[0] = x0;
        hz[0] = z0;
        hx[1] = x1;
        hz[1] = z0;
        hx[2] = x1;
        hz[2] = z1;
        hx[3] = x0;
        hz[3] = z1;
        return field.hole(hx, hz);
    }

    private final float[] hx = new float[4];
    private final float[] hz = new float[4];
    private final float[] cx = new float[4];
    private final float[] cy = new float[4];
    private final float[] cz = new float[4];
    /* the tops and the bed's heights at the drawn tile's corners (17 by 17) */
    private final float[] tops = new float[ALL];
    private final float[] beds = new float[ALL];
    /* how lit each corner is by the slope about it, as the snow lies and as the bed lay ({@link #corner}) */
    private final float[] litTop = new float[ALL];
    private final float[] litBed = new float[ALL];

    /** Draws the tiles {@link #holes} picked, the farthest first, then the lids. */
    void draw(Canvas canvas, Ahead eye) {
        canvas.dither(1F);
        int lit = SnowField.lit(SnowField.WHITE);
        int shade = SnowField.shade(SnowField.WHITE);
        Arrays.sort(farTiles, 0, fars, (a, b) -> Float.compare(b.far, a.far));
        for (int n = 0; n < fars; n++) {
            drawMarks(canvas, eye, farTiles[n], lit, shade);
        }
        canvas.dither(1F);
        for (int n = showing - 1; n >= 0; n--) { // the farthest first
            drawTile(canvas, eye, shown[n], lit, shade);
            drawnTiles++;
        }
        drawLids(canvas, eye, lit, shade);
        canvas.dither(1F);
    }

    private void drawTile(Canvas canvas, Ahead eye, Tile t, int lit, int shade) {
        Tile nx = tile(t.ix + 1, t.iz);
        Tile nz = tile(t.ix, t.iz + 1);
        Tile nxz = tile(t.ix + 1, t.iz + 1);
        int s = t.step;
        int i0 = t.c0;
        int i1 = t.c1 + 1;
        int j0 = t.r0;
        int j1 = t.r1 + 1;
        // which of the tiles about it are drawn whole: beside one that is not, the bed is not cut out, so a corner on
        // their edge shows the bed and a rut rises to it there (no slit where a rut meets the bed beside it)
        boolean west = whole(t.ix - 1, t.iz);
        boolean east = whole(nx);
        boolean south = whole(t.ix, t.iz - 1);
        boolean north = whole(nz);
        for (int j = j0; j <= j1; j += s) {
            for (int i = i0; i <= i1; i += s) {
                int k = j * (CELLS + 1) + i;
                beds[k] = bed(t, i, j);
                boolean edge = i == i0 || i == i1 || j == j0 || j == j1;
                tops[k] = !besideWhole(t, i, j, west, east, south, north, nxz) ? beds[k]
                        : edge || s == 1 ? top(t, nx, nz, nxz, i, j) : most(t, nx, nz, nxz, i, j, s, beds[k]);
            }
        }
        for (int j = j0; j <= j1; j += s) {
            for (int i = i0; i <= i1; i += s) {
                int k = j * (CELLS + 1) + i;
                litTop[k] = corner(tops, i, j, i0, i1, j0, j1, s);
                litBed[k] = corner(beds, i, j, i0, i1, j0, j1, s);
            }
        }
        float x0 = t.ix * tileSide;
        float z0 = t.iz * tileSide;
        // the skirts first: whatever of the tile is in front covers them; lit as the bed under the tile is, so one
        // that shows between the tile and the bed about it shows as the bed, not as a line of level snow's colour
        float soft = SnowField.soft(t.far);
        int row = CELLS + 1;
        float bedLight = SnowField.facing(SnowField.SHOWS, x0 + i0 * cell, beds[j0 * row + i0], z0 + j0 * cell,
                x0 + i1 * cell, beds[j0 * row + i1], z0 + j0 * cell, x0 + i0 * cell, beds[j1 * row + i0],
                z0 + j1 * cell);
        int skirt = field.show(canvas, Rgb.mix(shade, lit, SnowField.LEVEL + (bedLight - SnowField.LEVEL) * soft),
                x0 + tileSide / 2F, GROUND, z0 + tileSide / 2F);
        canvas.color(skirt);
        for (int i = i0; i < i1; i += s) {
            skirt(canvas, eye, x0, z0, i, j0, i + s, j0);
            skirt(canvas, eye, x0, z0, i, j1, i + s, j1);
        }
        for (int j = j0; j < j1; j += s) {
            skirt(canvas, eye, x0, z0, i0, j, i0, j + s);
            skirt(canvas, eye, x0, z0, i1, j, i1, j + s);
        }
        // the cells, from the far side of the tile to the near (as the eye sees it)
        boolean leftFirst = eyeX > x0 + tileSide / 2F;
        boolean backFirst = eyeZ > z0 + tileSide / 2F;
        for (int jn = j0; jn < j1; jn += s) {
            int j = backFirst ? jn : j1 - s - (jn - j0);
            for (int in = i0; in < i1; in += s) {
                int i = leftFirst ? in : i1 - s - (in - i0);
                cell(canvas, eye, x0, z0, i, j, s, lit, shade, soft);
            }
        }
    }

    /** Whether the tile {@code (ix, iz)} is drawn whole this frame. */
    private boolean whole(int ix, int iz) {
        return whole(tile(ix, iz));
    }

    private boolean whole(Tile o) {
        return o != null && o.wholeIn == frame;
    }

    /**
     * Whether every tile but {@code t} that shares its corner (i, j) is drawn whole this frame ({@code west} to
     * {@code north} the ones beside it, {@code nxz} the next along both): a corner inside it has none.
     */
    private boolean besideWhole(Tile t, int i, int j, boolean west, boolean east, boolean south, boolean north,
            Tile nxz) {
        boolean w = i == 0;
        boolean e = i == CELLS;
        boolean so = j == 0;
        boolean no = j == CELLS;
        if (!w && !e && !so && !no) {
            return true;
        }
        if (w && !west || e && !east || so && !south || no && !north) {
            return false;
        }
        if (e && no) {
            return whole(nxz);
        }
        if (w && so) {
            return whole(t.ix - 1, t.iz - 1);
        }
        if (e && so) {
            return whole(t.ix + 1, t.iz - 1);
        }
        return !(w && no) || whole(t.ix - 1, t.iz + 1);
    }

    /**
     * How lit corner (i, j) of heights {@code h} is by the slope about it
     * (from the corners {@link #LIGHT_REACH} steps each way, within i0..i1,
     * j0..j1), made {@link #SHOWS} times steeper: a rut's wall lit smoothly
     * along it, however it crosses the cells, and the two faces of a cell
     * lit nearly alike, so no row of teeth shows along a rut that runs
     * across the cells' diagonals.
     */
    private float corner(float[] h, int i, int j, int i0, int i1, int j0, int j1, int s) {
        int ia = Math.max(i0, i - LIGHT_REACH * s);
        int ib = Math.min(i1, i + LIGHT_REACH * s);
        int ja = Math.max(j0, j - LIGHT_REACH * s);
        int jb = Math.min(j1, j + LIGHT_REACH * s);
        int row = CELLS + 1;
        float dx = (h[j * row + ib] - h[j * row + ia]) / ((ib - ia) * cell) * SHOWS;
        float dz = (h[jb * row + i] - h[ja * row + i]) / ((jb - ja) * cell) * SHOWS;
        float len = (float) Math.sqrt(dx * dx + 1F + dz * dz);
        return SnowField.facingOut(-dx / len, 1F / len, -dz / len);
    }

    /**
     * The top at corner (i, j) as a cell {@code s} wide shows it: the change
     * from the bed about it, weighted by a tent half a cell each way, laid
     * on the bed there, so a rut narrower than the cell still shows, shallower
     * and wider, with no steps along it.
     */
    private float most(Tile t, Tile nx, Tile nz, Tile nxz, int i, int j, int s, float bed) {
        int r = s / 2;
        float sum = 0F;
        float weights = 0F;
        for (int b = Math.max(0, j - r); b <= Math.min(CELLS, j + r); b++) {
            for (int a = Math.max(0, i - r); a <= Math.min(CELLS, i + r); a++) {
                float w = (r + 1 - Math.abs(a - i)) * (r + 1 - Math.abs(b - j));
                sum += w * (top(t, nx, nz, nxz, a, b) - bed(t, a, b));
                weights += w;
            }
        }
        return Math.max(0F, bed + sum / weights);
    }

    /** Far off, tile {@code t}'s ruts as flat marks over the bed, a cell of four at a time, the deeper the thicker. */
    /* a far tile's corners in steps of four: the bed's height and the change from it */
    private final float[] markBed = new float[25];
    private final float[] markChange = new float[25];

    private void drawMarks(Canvas canvas, Ahead eye, Tile t, int lit, int shade) {
        Tile nx = tile(t.ix + 1, t.iz);
        Tile nz = tile(t.ix, t.iz + 1);
        Tile nxz = tile(t.ix + 1, t.iz + 1);
        float x0 = t.ix * tileSide;
        float z0 = t.iz * tileSide;
        int s = 4;
        int rgb = field.show(canvas, Rgb.mix(Rgb.mix(shade, lit, SnowField.LEVEL), Snow.TRENCH, BLUE), x0 + tileSide / 2F,
                GROUND, z0 + tileSide / 2F);
        canvas.color(rgb);
        // each corner's change once (none outside what was changed, give or take the tent about it)
        int n = CELLS / s + 1;
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < n; a++) {
                int i = a * s;
                int j = b * s;
                float bed = bed(t, i, j);
                markBed[b * n + a] = bed;
                markChange[b * n + a] = i < t.i0 - s || i > t.i1 + s || j < t.j0 - s || j > t.j1 + s ? 0F
                        : Math.min(0F, most(t, nx, nz, nxz, i, j, s, bed) - bed);
            }
        }
        for (int b = 0; b + 1 < n; b++) {
            for (int a = 0; a + 1 < n; a++) {
                float change = 0F;
                for (int k = 0; k < 4; k++) { // round the quad
                    int ka = a + ((k ^ k >> 1) & 1);
                    int kb = b + (k >> 1);
                    change += markChange[kb * n + ka] / 4F;
                    cx[k] = x0 + ka * s * cell;
                    cz[k] = z0 + kb * s * cell;
                    cy[k] = GROUND - markBed[kb * n + ka] - Snow.MARK_OVER;
                }
                if (change > -MARK_FROM) {
                    continue;
                }
                canvas.mark(true);
                canvas.dither(MARK_COVER * Math.min(1F, -change / BLUE_DEEP));
                if (eye.world(canvas, cx, cy, cz, 4)) {
                    drawnMarks++;
                }
            }
        }
        canvas.mark(false);
    }

    private void skirt(Canvas canvas, Ahead eye, float x0, float z0, int ia, int ja, int ib, int jb) {
        float ta = tops[ja * (CELLS + 1) + ia];
        float tb = tops[jb * (CELLS + 1) + ib];
        cx[0] = x0 + ia * cell;
        cz[0] = z0 + ja * cell;
        cy[0] = GROUND - ta;
        cx[1] = x0 + ib * cell;
        cz[1] = z0 + jb * cell;
        cy[1] = GROUND - tb;
        cx[2] = cx[1];
        cz[2] = cz[1];
        cy[2] = GROUND - tb + SKIRT;
        cx[3] = cx[0];
        cz[3] = cz[0];
        cy[3] = GROUND - ta + SKIRT;
        eye.world(canvas, cx, cy, cz, 4);
    }

    private void cell(Canvas canvas, Ahead eye, float x0, float z0, int i, int j, int s, int lit, int shade, float soft) {
        int a = j * (CELLS + 1) + i;
        int b = a + s;
        int c = a + s * (CELLS + 1);
        int d = c + s;
        // split along the diagonal whose ends stand nearer the same height: the rut's walls run smooth
        float ad = Math.abs(tops[a] - tops[d]);
        float bc = Math.abs(tops[b] - tops[c]);
        // where that diagonal runs along the wall (its ends alike, the other's not) each face takes its own
        // corners' light, a band along the wall; where neither does (a wall along the cells' rows) both faces
        // take the cell's, or the two would differ every half cell along it: a row of teeth
        own = Math.abs(ad - bc) / (ad + bc + 1e-3F);
        cellRelief = (litTop[a] + litTop[b] + litTop[c] + litTop[d] - litBed[a] - litBed[b] - litBed[c] - litBed[d])
                / 4F;
        cellChange = (tops[a] - beds[a] + tops[b] - beds[b] + tops[c] - beds[c] + tops[d] - beds[d]) / 4F;
        if (ad <= bc) {
            face(canvas, eye, x0, z0, a, b, d, lit, shade, soft);
            face(canvas, eye, x0, z0, a, d, c, lit, shade, soft);
        } else {
            face(canvas, eye, x0, z0, a, b, c, lit, shade, soft);
            face(canvas, eye, x0, z0, b, d, c, lit, shade, soft);
        }
    }

    /* the cell being drawn: how much each face takes its own corners' light (1) or the cell's (0), and the cell's */
    private float own;
    private float cellRelief;
    private float cellChange;

    /**
     * One face of a cell, through its corners {@code a, b, c}: lit as the bed's facet under it plus what the
     * pressing and heaping changed of the light at its corners (each corner lit by the slope about it, so a rut's
     * wall shades smoothly along it however it crosses the cells, with no teeth where the diagonals change), its
     * shade {@code soft} of its own ({@link SnowField#soft}), tinted by how far its corners were pressed or heaped.
     * A face takes its own three corners where its cell's split runs along a wall (a rut across the cells steps half
     * a cell at a time, not a whole one), its cell's four where it does not ({@link #own}).
     */
    private void face(Canvas canvas, Ahead eye, float x0, float z0, int a, int b, int c, int lit, int shade,
            float soft) {
        for (int n = 0; n < 3; n++) {
            int at = n == 0 ? a : n == 1 ? b : c;
            cx[n] = x0 + (at % (CELLS + 1)) * cell;
            cz[n] = z0 + (at / (CELLS + 1)) * cell;
            cy[n] = GROUND - tops[at];
        }
        // a face turned from the eye is hidden by those in front of it (the snow is one surface seen from above),
        // and stays hidden from where the camera moves to before the next tick
        float ux = cx[1] - cx[0];
        float uy = cy[1] - cy[0];
        float uz = cz[1] - cz[0];
        float wx = cx[2] - cx[0];
        float wy = cy[2] - cy[0];
        float wz = cz[2] - cz[0];
        float nx = uy * wz - uz * wy;
        float ny = uz * wx - ux * wz;
        float nz = ux * wy - uy * wx;
        if (ny > 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz; // turned up (y grows downwards)
        }
        if (eye.turnedFrom(cx[0], cy[0], cz[0], nx, ny, nz)) {
            turnedAway++;
            return;
        }
        // lit as the bed's facet under it is, and by what the pressing and heaping changed of its slope: the bed as
        // it lay looks as the bed about the tile does, and the light changes smoothly from there into a rut
        float f = SnowField.facing(SnowField.SHOWS, cx[0], beds[a], cz[0], cx[1], beds[b], cz[1], cx[2], beds[c], cz[2]);
        float same = Math.max(Math.abs(tops[a] - beds[a]),
                Math.max(Math.abs(tops[b] - beds[b]), Math.abs(tops[c] - beds[c])));
        float relief = same < SAME ? 0F : own * (litTop[a] + litTop[b] + litTop[c] - litBed[a] - litBed[b] - litBed[c])
                / 3F + (1F - own) * cellRelief;
        float change = own * (tops[a] - beds[a] + tops[b] - beds[b] + tops[c] - beds[c]) / 3F
                + (1F - own) * cellChange;
        if (relief != 0F) {
            f = Math.max(0F, Math.min(1F, f + relief));
        }
        int rgb = Rgb.mix(shade, lit, SnowField.LEVEL + (f - SnowField.LEVEL) * soft);
        if (change < 0F) {
            // eased in, so the faces at a rut's edge, a corner or two of them pressed, barely differ from the bed
            rgb = Rgb.mix(rgb, Snow.TRENCH, BLUE * smooth(-change / BLUE_DEEP));
        } else if (change > 0F) {
            rgb = Rgb.mix(rgb, lit, WHITER * Math.min(1F, change / WHITER_HIGH));
        }
        canvas.color(field.show(canvas, rgb, (cx[0] + cx[1] + cx[2]) / 3F, GROUND, (cz[0] + cz[1] + cz[2]) / 3F));
        if (eye.world(canvas, cx, cy, cz, 3)) {
            drawnFaces++;
        }
    }

    /* a lid's corners as drawn: where they lie and how high (the bed as the tiles have it, and the change) */
    private final float[] lidCx = new float[LID_CORNERS];
    private final float[] lidCy = new float[LID_CORNERS];
    private final float[] lidCz = new float[LID_CORNERS];
    private final float[] lidUp = new float[LID_CORNERS];
    private final boolean[] lidSame = new boolean[LID_CORNERS];

    private void drawLids(Canvas canvas, Ahead eye, int lit, int shade) {
        for (int n = 0; n < lids; n++) {
            int at = n * LID;
            float vx = lid[at + 4];
            float vz = lid[at + 5];
            float dx = (lid[at] + lid[at + 2]) / 2F - eyeX;
            float dz = (lid[at + 1] + lid[at + 3]) / 2F - eyeZ;
            if (dx * dx + dz * dz > seen * seen) {
                continue;
            }
            int rows = lidRows[n];
            for (int k = 0; k <= rows; k++) {
                for (int i = 0; i <= LID_ACROSS; i++) {
                    int c = k * (LID_ACROSS + 1) + i;
                    float x = lidX(n, i, k);
                    float z = lidZ(n, i, k);
                    // the bed as the tiles under it have it, changed as the snow there was before the car came
                    float bed = bedAt(x, z);
                    bed = Float.isNaN(bed) ? field.height(x, z) : bed;
                    float change = lidChange[n * LID_CORNERS + c];
                    lidSame[c] = Math.abs(changeAt(x, z) - change) < LID_SAME;
                    lidCx[c] = x;
                    lidCz[c] = z;
                    lidUp[c] = change;
                    lidCy[c] = GROUND - Math.max(0F, bed + change);
                }
            }
            float soft = SnowField.soft((float) Math.sqrt(dx * dx + dz * dz));
            // from where the end will be (still) to where it is (moving on with the car), both across the car
            eye.stretch(lid[at] + vx, lid[at + 1] + vz, lid[at], lid[at + 1], lid[at + 2] - lid[at],
                    lid[at + 3] - lid[at + 1], vx, 0F, vz);
            eye.settle(lidCy, LID_ACROSS); // and down or up to the snow as it was where the end will be (the far row)
            for (int k = 0; k < rows; k++) {
                for (int i = 0; i < LID_ACROSS; i++) {
                    int c = k * (LID_ACROSS + 1) + i;
                    int d = c + LID_ACROSS + 1;
                    if (!lidSame[c] || !lidSame[c + 1] || !lidSame[d + 1] || !lidSame[d]) {
                        lidQuad(canvas, eye, c, c + 1, d + 1, d, lit, shade, soft);
                    }
                }
            }
            eye.still();
        }
    }

    /** A piece of a lid through corners {@code a, b, c, d}, lit and tinted as a face of the tiles is ({@link #face}). */
    private void lidQuad(Canvas canvas, Ahead eye, int a, int b, int c, int d, int lit, int shade, float soft) {
        lidCorner(0, a);
        lidCorner(1, b);
        lidCorner(2, c);
        lidCorner(3, d);
        float f = SnowField.facing(SnowField.SHOWS, cx[0], GROUND - cy[0], cz[0], cx[1], GROUND - cy[1], cz[1], cx[2],
                GROUND - cy[2], cz[2]);
        int rgb = Rgb.mix(shade, lit, SnowField.LEVEL + (f - SnowField.LEVEL) * soft);
        float change = (lidUp[a] + lidUp[b] + lidUp[c] + lidUp[d]) / 4F;
        if (change < 0F) {
            rgb = Rgb.mix(rgb, Snow.TRENCH, BLUE * smooth(-change / BLUE_DEEP));
        } else if (change > 0F) {
            rgb = Rgb.mix(rgb, lit, WHITER * Math.min(1F, change / WHITER_HIGH));
        }
        canvas.color(field.show(canvas, rgb, (cx[0] + cx[2]) / 2F, GROUND, (cz[0] + cz[2]) / 2F));
        eye.world(canvas, cx, cy, cz, 4);
    }

    private void lidCorner(int k, int c) {
        cx[k] = lidCx[c];
        cy[k] = lidCy[c];
        cz[k] = lidCz[c];
    }
}
