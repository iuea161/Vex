package dev.customsky;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;

/** Loads MCPatcher/OptiFine custom sky layers from resource packs and draws them with plain GL state and the Tessellator. */
public final class CustomSky implements IResourceManagerReloadListener {
    private static final Logger LOG = LogManager.getLogger("CustomSky");
    /** Cera already draws these skies on the OpenGL renderer. */
    private static final boolean ENABLED = !FabricLoader.getInstance().isModLoaded("cera");
    private static final String[] ROOTS = {"mcpatcher", "optifine"};
    private static final int[] WORLDS = {0, 1};
    /** Index gaps tolerated before a world's layer list is considered finished. */
    private static final int MAX_GAP = 8;
    private static final Map<Integer, List<SkyLayer>> LAYERS = new HashMap<>();
    private static final Map<Integer, ResourceLocation> SUNS = new HashMap<>();
    private static final Map<Integer, ResourceLocation> MOONS = new HashMap<>();

    private CustomSky() {
    }

    public static void register() {
        if (!ENABLED) return;
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(new CustomSky());
    }

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
        LAYERS.clear();
        SUNS.clear();
        MOONS.clear();
        invalidateBake();
        if ("false".equals(System.getProperty("luka.customSky"))) return;
        for (int world : WORLDS) {
            for (String root : ROOTS) {
                celestial(manager, SUNS, root, world, "sun.png");
                celestial(manager, MOONS, root, world, "moon_phases.png");
                List<SkyLayer> layers = load(manager, root, world);
                if (!layers.isEmpty()) {
                    LAYERS.put(world, layers);
                    LOG.info("Loaded {} sky layers for world {} from {}", layers.size(), world, root);
                    break;
                }
            }
        }
    }

    private static void celestial(IResourceManager manager, Map<Integer, ResourceLocation> into, String root, int world, String file) {
        if (into.containsKey(world)) return;
        ResourceLocation location = new ResourceLocation("minecraft", root + "/sky/world" + world + "/" + file);
        try {
            manager.getResource(location).getInputStream().close();
            into.put(world, location);
        } catch (IOException | RuntimeException ignored) {
        }
    }

    /** The texture to use for the sun or moon; the pack's when it has one and the world has custom sky layers. */
    public static ResourceLocation celestial(ResourceLocation original, boolean sun) {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        if (world == null || !active()) return original;
        ResourceLocation replacement = (sun ? SUNS : MOONS).get(world.provider.getDimensionId());
        return replacement != null ? replacement : original;
    }

    private static List<SkyLayer> load(IResourceManager manager, String root, int world) {
        List<SkyLayer> layers = new ArrayList<>();
        String directory = root + "/sky/world" + world + "/";
        int misses = 0;
        for (int index = 0; misses < MAX_GAP; index++) {
            String path = directory + "sky" + index + ".properties";
            Properties properties = new Properties();
            try (InputStream in = manager.getResource(new ResourceLocation("minecraft", path)).getInputStream()) {
                properties.load(in);
            } catch (IOException e) {
                if (index > 0) misses++;
                continue;
            } catch (RuntimeException e) {
                LOG.warn("Could not read {}: {}", path, e.toString());
                continue;
            }
            misses = 0;
            SkyLayer layer = SkyLayer.parse(properties, path, directory + "sky" + index + ".png");
            if (layer == null) {
                LOG.warn("Skipping invalid sky layer {}", path);
                continue;
            }
            try {
                manager.getResource(layer.texture).getInputStream().close();
                layers.add(layer);
            } catch (IOException e) {
                LOG.warn("Skipping sky layer {}: no texture {}", path, layer.texture);
            }
        }
        return layers;
    }

    private static List<SkyLayer> current() {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        if (world == null || LAYERS.isEmpty()) return Collections.emptyList();
        List<SkyLayer> layers = LAYERS.get(world.provider.getDimensionId());
        return layers == null ? Collections.<SkyLayer>emptyList() : layers;
    }

    public static boolean active() {
        return !current().isEmpty();
    }

    // ---- Cached GPU-baked 3x2 skybox ----
    // Packs with 4-14 overlapping 2K-3K sky layers saturate Apple Silicon memory bandwidth when redrawn every frame
    // (8 blended full-screen passes = ~1.1 ms/frame = ~900 FPS cap). Because sky layers only depend on worldTime, rain,
    // and base sky colour (never camera angle or position), baking all active layers into one 3x2 Framebuffer when time
    // or sky colour changes reduces every rendered frame to 1 opaque draw call with identical visuals.
    private static final int FACE_SIZE = 640;
    private static final int ATLAS_W = FACE_SIZE * 3;
    private static final int ATLAS_H = FACE_SIZE * 2;
    private static final FloatBuffer PROJ_BUF = createProjBuffer();
    private static final FloatBuffer[] FACE_VIEWS = createFaceViews();
    private static final int[] FACE_COLS = {0, 1, 2, 1, 2, 0};
    private static final int[] FACE_ROWS = {0, 1, 0, 0, 1, 1};

    private static Framebuffer skyFbo;
    private static boolean bakeFailed;
    private static boolean bakeValid;
    private static int bakedDim = Integer.MIN_VALUE;
    private static double bakedWorldTime = Double.NaN;
    private static float bakedRain = -1.0F;
    private static float bakedR = -1.0F, bakedG = -1.0F, bakedB = -1.0F;
    private static boolean bakedAnaglyph;
    private static int bakedLayerCount;
    private static java.lang.reflect.Method shaderpacksActive;
    private static boolean shaderpacksChecked;

    private static void invalidateBake() {
        bakeValid = false;
        bakedWorldTime = Double.NaN;
    }

    private static boolean isShaderpackActive() {
        if (!shaderpacksChecked) {
            shaderpacksChecked = true;
            try {
                shaderpacksActive = Class.forName("yt.ren.astatine.shaderpack.Shaderpacks").getMethod("isActive");
            } catch (Throwable ignored) {
                shaderpacksActive = null;
            }
        }
        if (shaderpacksActive == null) return false;
        try {
            return Boolean.TRUE.equals(shaderpacksActive.invoke(null));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static FloatBuffer createProjBuffer() {
        FloatBuffer buf = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        float near = 1.0F;
        float far = 200.0F;
        // Align cube face corners (+-1) to outer pixel centers (0.5 .. FACE_SIZE - 0.5) so adjacent atlas tiles never bleed.
        float scale = (FACE_SIZE - 1.0F) / FACE_SIZE;
        buf.put(0, scale);
        buf.put(5, scale);
        buf.put(10, -(far + near) / (far - near));
        buf.put(11, -1.0F);
        buf.put(14, -(2.0F * far * near) / (far - near));
        return buf;
    }

    private static FloatBuffer faceMatrix(float rx, float ry, float rz, float ux, float uy, float uz, float bx, float by, float bz) {
        FloatBuffer buf = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        buf.put(0, rx);  buf.put(1, ux);  buf.put(2, bx);  buf.put(3, 0.0F);
        buf.put(4, ry);  buf.put(5, uy);  buf.put(6, by);  buf.put(7, 0.0F);
        buf.put(8, rz);  buf.put(9, uz);  buf.put(10, bz); buf.put(11, 0.0F);
        buf.put(12, 0.0F); buf.put(13, 0.0F); buf.put(14, 0.0F); buf.put(15, 1.0F);
        return buf;
    }

    private static FloatBuffer[] createFaceViews() {
        return new FloatBuffer[] {
            // (0,0) Bottom (-Y): R=(1,0,0), U=(0,0,-1), B=(0,1,0)
            faceMatrix(1, 0, 0,  0, 0, -1,  0, 1, 0),
            // (1,1) North (-Z):  R=(1,0,0), U=(0,1,0),  B=(0,0,1)
            faceMatrix(1, 0, 0,  0, 1, 0,   0, 0, 1),
            // (2,0) South (+Z):  R=(-1,0,0), U=(0,1,0), B=(0,0,-1)
            faceMatrix(-1, 0, 0, 0, 1, 0,   0, 0, -1),
            // (1,0) Top (+Y):    R=(1,0,0), U=(0,0,1),  B=(0,-1,0)
            faceMatrix(1, 0, 0,  0, 0, 1,   0, -1, 0),
            // (2,1) East (+X):   R=(0,0,1), U=(0,1,0),  B=(-1,0,0)
            faceMatrix(0, 0, 1,  0, 1, 0,   -1, 0, 0),
            // (0,1) West (-X):   R=(0,0,-1), U=(0,1,0), B=(1,0,0)
            faceMatrix(0, 0, -1, 0, 1, 0,   1, 0, 0)
        };
    }

    private static boolean canUseBake(int activeCount) {
        return !bakeFailed
                && activeCount >= 2
                && OpenGlHelper.isFramebufferEnabled()
                && System.getProperty("luka.rendering") == null
                && !isShaderpackActive();
    }

    private static void drawSunriseGlow(WorldClient world, float partialTicks, float[] sunrise, boolean anaglyph) {
        GlStateManager.disableTexture2D();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(MathHelper.sin(world.getCelestialAngleRadians(partialTicks)) < 0.0F ? 180.0F : 0.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        float r = sunrise[0], g = sunrise[1], b = sunrise[2];
        if (anaglyph) {
            float nr = (r * 30.0F + g * 59.0F + b * 11.0F) / 100.0F;
            float ng = (r * 30.0F + g * 70.0F) / 100.0F;
            float nb = (r * 30.0F + b * 70.0F) / 100.0F;
            r = nr; g = ng; b = nb;
        }
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(0.0D, 100.0D, 0.0D).color(r, g, b, sunrise[3]).endVertex();
        for (int j = 0; j <= 16; ++j) {
            float rad = j * (float) Math.PI * 2.0F / 16.0F;
            float s = MathHelper.sin(rad);
            float c = MathHelper.cos(rad);
            wr.pos(s * 120.0F, c * 120.0F, -c * 40.0F * sunrise[3]).color(r, g, b, 0.0F).endVertex();
        }
        tess.draw();
        GlStateManager.popMatrix();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
    }

    private static boolean bakeSky(Minecraft mc, WorldClient world, List<SkyLayer> layers,
            double worldTime, float rain, float angle, float partialTicks,
            int dim, float baseR, float baseG, float baseB, float[] sunrise, boolean anaglyph) {
        try {
            if (skyFbo == null) {
                skyFbo = new Framebuffer(ATLAS_W, ATLAS_H, false);
                skyFbo.setFramebufferFilter(GL11.GL_LINEAR);
            }
            skyFbo.bindFramebuffer(false);
            GlStateManager.viewport(0, 0, ATLAS_W, ATLAS_H);
            GlStateManager.clearColor(baseR, baseG, baseB, 1.0F);
            GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            PROJ_BUF.rewind();
            GlStateManager.multMatrix(PROJ_BUF);

            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();

            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableFog();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GL11.glEnable(GL11.GL_SCISSOR_TEST);

            for (int f = 0; f < 6; f++) {
                int vx = FACE_COLS[f] * FACE_SIZE;
                int vy = FACE_ROWS[f] * FACE_SIZE;
                GlStateManager.viewport(vx, vy, FACE_SIZE, FACE_SIZE);
                GL11.glScissor(vx, vy, FACE_SIZE, FACE_SIZE);

                GlStateManager.loadIdentity();
                FloatBuffer view = FACE_VIEWS[f];
                view.rewind();
                GlStateManager.multMatrix(view);

                if (sunrise != null) {
                    drawSunriseGlow(world, partialTicks, sunrise, anaglyph);
                }
                for (int i = 0, n = layers.size(); i < n; i++) {
                    SkyLayer layer = layers.get(i);
                    float brightness = layer.brightness(worldTime, rain);
                    if (brightness < 1.0E-4F) continue;
                    mc.getTextureManager().bindTexture(layer.texture);
                    layer.blend.apply(brightness);
                    GlStateManager.pushMatrix();
                    GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
                    if (layer.rotate) GlStateManager.rotate(angle * layer.speed, layer.axisX, layer.axisY, layer.axisZ);
                    GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
                    drawCube();
                    GlStateManager.popMatrix();
                }
            }

            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.enableDepth();

            mc.getFramebuffer().bindFramebuffer(true);

            bakedDim = dim;
            bakedWorldTime = worldTime;
            bakedRain = rain;
            bakedR = baseR;
            bakedG = baseG;
            bakedB = baseB;
            bakedAnaglyph = anaglyph;
            bakedLayerCount = layers.size();
            bakeValid = true;
            return true;
        } catch (Throwable error) {
            LOG.warn("CustomSky FBO cache unavailable; falling back to direct multi-pass sky", error);
            bakeFailed = true;
            bakeValid = false;
            try {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                GlStateManager.enableDepth();
                mc.getFramebuffer().bindFramebuffer(true);
            } catch (Throwable ignored) {
            }
            return false;
        }
    }

    /** Draws the current world's layers. Leaves blending on and the colour white; the caller restores its blend function. */
    public static void render(float partialTicks) {
        List<SkyLayer> layers = current();
        if (layers.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.theWorld;
        double worldTime = world.getWorldTime() + partialTicks;
        float rain = world.getRainStrength(partialTicks);
        float angle = world.getCelestialAngle(partialTicks) * 360.0F;

        int activeCount = 0;
        for (int i = 0, n = layers.size(); i < n; i++) {
            if (layers.get(i).brightness(worldTime, rain) >= 1.0E-4F) activeCount++;
        }
        if (activeCount == 0) return;

        if (canUseBake(activeCount)) {
            int dim = world.provider.getDimensionId();
            boolean anaglyph = mc.gameSettings != null && mc.gameSettings.anaglyph;
            float baseR = 0.0F, baseG = 0.0F, baseB = 0.0F;
            float[] sunrise = null;
            if (dim == 0 && mc.getRenderViewEntity() != null) {
                Vec3 sky = world.getSkyColor(mc.getRenderViewEntity(), partialTicks);
                baseR = (float) sky.xCoord;
                baseG = (float) sky.yCoord;
                baseB = (float) sky.zCoord;
                if (anaglyph) {
                    float nr = (baseR * 30.0F + baseG * 59.0F + baseB * 11.0F) / 100.0F;
                    float ng = (baseR * 30.0F + baseG * 70.0F) / 100.0F;
                    float nb = (baseR * 30.0F + baseB * 70.0F) / 100.0F;
                    baseR = nr; baseG = ng; baseB = nb;
                }
                sunrise = world.provider.calcSunriseSunsetColors(world.getCelestialAngle(partialTicks), partialTicks);
            }

            boolean dirty = !bakeValid
                    || skyFbo == null
                    || dim != bakedDim
                    || anaglyph != bakedAnaglyph
                    || layers.size() != bakedLayerCount
                    || Math.abs(worldTime - bakedWorldTime) >= 1.0D
                    || Math.abs(rain - bakedRain) >= 0.005F
                    || Math.abs(baseR - bakedR) + Math.abs(baseG - bakedG) + Math.abs(baseB - bakedB) >= 0.004F;

            if (!dirty || bakeSky(mc, world, layers, worldTime, rain, angle, partialTicks, dim, baseR, baseG, baseB, sunrise, anaglyph)) {
                GlStateManager.disableCull();
                GlStateManager.disableBlend();
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                skyFbo.bindFramebufferTexture();
                drawBakedCube();
                skyFbo.unbindFramebufferTexture();
                GlStateManager.enableBlend();
                GlStateManager.enableCull();
                return;
            }
        }

        GlStateManager.disableCull();
        for (SkyLayer layer : layers) {
            float brightness = layer.brightness(worldTime, rain);
            if (brightness < 1.0E-4F) continue;
            mc.getTextureManager().bindTexture(layer.texture);
            layer.blend.apply(brightness);
            GlStateManager.pushMatrix();
            // The cube is laid out in world directions. Layer rotation is defined in the frame the sun rotates in.
            GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
            if (layer.rotate) GlStateManager.rotate(angle * layer.speed, layer.axisX, layer.axisY, layer.axisZ);
            GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
            drawCube();
            GlStateManager.popMatrix();
        }
        GlStateManager.enableBlend();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * The cube is drawn at half the size packs are made for (100). Its corners are then 87 blocks away instead of 173, inside
     * the 128-block clip distance the game uses for the sky at render distance 4; at the full size the corners were cut off
     * and plain sky showed through as a wedge toward the horizon (2026-11-28 report, "! Blue 128x" pack). The sky is drawn
     * without fog or depth writes, so the size does not change how it looks.
     */
    private static final double SCALE = 0.5;

    /**
     * A 3x2 texture grid: top row bottom, top, south; bottom row west, north, east. All six faces, the pack's own pictures,
     * as OptiFine and Skyboxify draw it; vanilla's lower sky is switched off while a custom sky is on (cbui
     * SkyHorizonRenderGlobalMixin), so looking down shows the pack's sky, not a dark square.
     */
    private static void drawCube() {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
        face(buffer, -100, -100, -100, -100, -100, 100, 100, -100, 100, 100, -100, -100, 0, 0);
        face(buffer, -100, 100, -100, -100, -100, -100, 100, -100, -100, 100, 100, -100, 1, 1);
        face(buffer, 100, 100, 100, 100, -100, 100, -100, -100, 100, -100, 100, 100, 2, 0);
        face(buffer, -100, 100, 100, -100, 100, -100, 100, 100, -100, 100, 100, 100, 1, 0);
        face(buffer, 100, 100, -100, 100, -100, -100, 100, -100, 100, 100, 100, 100, 2, 1);
        face(buffer, -100, 100, 100, -100, -100, 100, -100, -100, -100, -100, 100, -100, 0, 1);
        tessellator.draw();
    }

    private static void face(WorldRenderer b, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy,
                             double cz, double dx, double dy, double dz, int column, int row) {
        double u0 = column / 3.0, u1 = (column + 1) / 3.0, v0 = row * 0.5, v1 = (row + 1) * 0.5;
        b.pos(ax * SCALE, ay * SCALE, az * SCALE).tex(u0, v0).endVertex();
        b.pos(bx * SCALE, by * SCALE, bz * SCALE).tex(u0, v1).endVertex();
        b.pos(cx * SCALE, cy * SCALE, cz * SCALE).tex(u1, v1).endVertex();
        b.pos(dx * SCALE, dy * SCALE, dz * SCALE).tex(u1, v0).endVertex();
    }

    /** Samples the GPU-baked 3x2 Framebuffer with half-texel edge insets and OpenGL FBO vertical UV orientation. */
    private static void drawBakedCube() {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
        bakedFace(buffer, -100, -100, -100, -100, -100, 100, 100, -100, 100, 100, -100, -100, 0, 0);
        bakedFace(buffer, -100, 100, -100, -100, -100, -100, 100, -100, -100, 100, 100, -100, 1, 1);
        bakedFace(buffer, 100, 100, 100, 100, -100, 100, -100, -100, 100, -100, 100, 100, 2, 0);
        bakedFace(buffer, -100, 100, 100, -100, 100, -100, 100, 100, -100, 100, 100, 100, 1, 0);
        bakedFace(buffer, 100, 100, -100, 100, -100, -100, 100, -100, 100, 100, 100, 100, 2, 1);
        bakedFace(buffer, -100, 100, 100, -100, -100, 100, -100, -100, -100, -100, 100, -100, 0, 1);
        tessellator.draw();
    }

    private static void bakedFace(WorldRenderer b, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy,
                                  double cz, double dx, double dy, double dz, int column, int row) {
        double u0 = (column * FACE_SIZE + 0.5D) / ATLAS_W;
        double u1 = ((column + 1) * FACE_SIZE - 0.5D) / ATLAS_W;
        double vTop = ((row + 1) * FACE_SIZE - 0.5D) / ATLAS_H;
        double vBot = (row * FACE_SIZE + 0.5D) / ATLAS_H;
        b.pos(ax * SCALE, ay * SCALE, az * SCALE).tex(u0, vTop).endVertex();
        b.pos(bx * SCALE, by * SCALE, bz * SCALE).tex(u0, vBot).endVertex();
        b.pos(cx * SCALE, cy * SCALE, cz * SCALE).tex(u1, vBot).endVertex();
        b.pos(dx * SCALE, dy * SCALE, dz * SCALE).tex(u1, vTop).endVertex();
    }
}
