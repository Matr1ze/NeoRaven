package xyz.daikirai.gui.onyx.menu;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraftforge.fml.common.ProgressManager;
import net.minecraftforge.fml.common.ProgressManager.ProgressBar;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

public final class StartupAnimation {
   private static final String NAME = "NeoRaven";
   private static final int[] LETTERS = new int[8];
   private static final float[] ADVANCE = new float[8];
   private static final int TERMS = 110;
   private static final int SAMPLES = 512;
   private static final int PATH = 720;
   private static final float BIG = 210.0F;
   private static final float SMALL = 116.0F;
   private static final float GAP = 30.0F;
   private static int raven;
   private static int halo;
   private static float wordWidth;
   private static float imageSize = 128.0F;
   private static float shownProgress;
   private static float offX;
   private static float offY;
   private static long started;
   private static final StartupProgress PROGRESS = new StartupProgress();
   private static final WaitingParticles PARTICLES = new WaitingParticles();
   private static float particleFrame = -1.0F;
   private static boolean finished;
   private static boolean completing;
   private static int[] freq = new int[0];
   private static float[] re = new float[0];
   private static float[] im = new float[0];
   private static float[] pathX = new float[0];
   private static float[] pathY = new float[0];

   private StartupAnimation() {
   }

   public static boolean completed() {
      return finished;
   }

   public static void loadingStage(String state) {
      PROGRESS.advance(state);
   }

   public static void prepare() {
      if (raven == 0 && Display.isCreated()) {
         initialize();
      }
   }

   public static void draw() {
      drawFrame(-1.0F, Float.NaN, Float.NaN);
   }

   static void drawPreview(float time, float pointerX, float pointerY) {
      drawFrame(time, pointerX, pointerY);
   }

   private static void drawFrame(float previewTime, float pointerX, float pointerY) {
      if (!finished && Display.isCreated()) {
         GL11.glPushAttrib(1048575);
         GL11.glMatrixMode(5889);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();
         int pw = Math.max(1, Display.getWidth());
         int ph = Math.max(1, Display.getHeight());
         float scale = Math.min(pw / 900.0F, ph / 600.0F);
         float w = pw / scale;
         float h = ph / scale;
         GL11.glOrtho(0.0, w, h, 0.0, -1.0, 1.0);
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();

         try {
            GL11.glViewport(0, 0, pw, ph);
            GL11.glDisable(2929);
            GL11.glDisable(2896);
            GL11.glDisable(3008);
            GL11.glDisable(2884);
            GL11.glDisable(3089);
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glEnable(2848);
            GL11.glHint(3154, 4354);
            if (raven == 0) {
               initialize();
            }

            if (started == 0L) {
               started = System.nanoTime();
            }

            float t = previewTime >= 0.0F ? previewTime : (float)(System.nanoTime() - started) / 1.0E9F;
            GL11.glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
            GL11.glClear(16384);
            background(w, h);
            float cx = w / 2.0F;
            float cy = h * 0.45F;
            float intro = emphasized(t / 0.7F);
            float trace = smooth((t - 0.35F) / 3.0F);
            float reveal = standard((t - 3.35F) / 0.6F);
            float settle = emphasized((t - 3.7F) / 1.0F);
            boolean traced = freq.length > 0;
            if (!traced) {
               reveal = intro;
            }

            float idle = smooth((t - 5.0F) / 0.8F);
            float stacked = emphasized((t - 8.2F) / 1.8F);
            float groupWidth = 146.0F + wordWidth;
            float size = mix(210.0F * mix(0.6F, 1.0F, intro), 116.0F, settle);
            size = mix(size, 138.0F, stacked);
            size *= 1.0F + 0.018F * (float)Math.sin(t * 2.2) * idle;
            float boxX = mix(cx, cx - groupWidth / 2.0F + 58.0F, settle);
            boxX = mix(boxX, cx, stacked);
            float boxY = mix(cy, h / 2.0F, stacked);
            float radius = mix(size / 2.0F, size * 0.3F, settle);
            radius = mix(radius, size * (0.34F + 0.025F * (float)Math.sin(t * 0.65F)), stacked);
            float light = 0.1F + 0.05F * (float)Math.sin(t * 1.6) * idle + 0.25F * pulse(t, 3.35F, 0.9F);
            texture(halo, boxX - size * 1.6F, boxY - size * 1.6F, size * 3.2F, size * 3.2F, light * intro);
            openingSeeds(boxX, boxY, t);
            ripples(boxX, boxY, size, t);
            tonalLayers(boxX, boxY, size, radius, t, settle, stacked);
            roundRect(boxX - size / 2.0F, boxY - size / 2.0F, size, size, radius, 0.12F, intro);
            roundOutline(boxX - size / 2.0F, boxY - size / 2.0F, size, size, radius, 0.3F, intro * 0.55F);
            contourMotion(boxX, boxY, size, t, intro, reveal);
            float unit = size * 0.7F / imageSize;
            float epicycleAlpha = intro * (1.0F - reveal);
            if (traced && epicycleAlpha > 0.01F) {
               epicycles(boxX, boxY, unit, trace, epicycleAlpha);
            }

            if (traced) {
               burst(cx, cy, 147.0F / imageSize, t);
            }

            if (reveal > 0.01F) {
               float s = imageSize * unit * mix(0.92F, 1.0F, reveal);
               float k = s / imageSize;
               texture(raven, boxX - s / 2.0F - offX * k, boxY - s / 2.0F - offY * k, s, s, reveal);
            }

            brackets(boxX, boxY, size, t, idle * (1.0F - stacked));
            waitingParticles(boxX, boxY, w, h, scale, t, pointerX, pointerY);
            float wordLeft = mix(cx - groupWidth / 2.0F + 116.0F + 30.0F, cx - wordWidth / 2.0F, stacked);
            float wordY = mix(cy - 8.0F, h / 2.0F + 112.0F, stacked);
            float x = wordLeft;

            for (int i = 0; i < "NeoRaven".length(); i++) {
               float d = emphasized((t - 3.95F - i * 0.06F) / 0.75F);
               float rebound = pulse(t, 4.1F + i * 0.06F, 0.66F);
               float wave = t > 10.2F ? pulse((t - 10.2F) % 6.8F, i * 0.09F, 0.9F) : 0.0F;
               float gy = wordY + 22.0F * (1.0F - d) - 3.5F * rebound - 2.4F * wave * stacked;
               float cell = 96.0F * (mix(1.18F, 1.0F, d) + 0.025F * rebound);
               GL11.glPushMatrix();
               GL11.glTranslatef(x + ADVANCE[i] / 2.0F, gy, 0.0F);
               GL11.glRotatef((i % 2 == 0 ? -5 : 5) * (1.0F - d), 0.0F, 0.0F, 1.0F);
               texture(LETTERS[i], -cell / 2.0F, -cell / 2.0F, cell, cell, d);
               GL11.glPopMatrix();
               x += ADVANCE[i];
            }

            underline(wordLeft, wordY + 42.0F, t);
            drawProgress(w, h, t);
         } finally {
            GL11.glMatrixMode(5888);
            GL11.glPopMatrix();
            GL11.glMatrixMode(5889);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
         }
      }
   }

   private static void initialize() {
      Font letterFont = new Font("SansSerif", 1, 84);

      try (InputStream in = StartupAnimation.class.getResourceAsStream("/assets/onyx/font/ttf/googlesansflex_24pt-medium.ttf")) {
         if (in != null) {
            letterFont = Font.createFont(0, in).deriveFont(84.0F);
         }
      } catch (Exception var37) {
      }

      wordWidth = 0.0F;

      for (int i = 0; i < "NeoRaven".length(); i++) {
         BufferedImage letter = new BufferedImage(128, 128, 2);
         Graphics2D g = letter.createGraphics();
         quality(g);
         g.setFont(letterFont);
         g.setColor(new Color(242, 242, 242));
         FontMetrics metrics = g.getFontMetrics();
         String value = "NeoRaven".substring(i, i + 1);
         g.drawString(value, (128 - metrics.stringWidth(value)) / 2, (128 - metrics.getHeight()) / 2 + metrics.getAscent());
         ADVANCE[i] = metrics.stringWidth(value) * 96.0F / 128.0F + 1.5F;
         wordWidth = wordWidth + ADVANCE[i];
         g.dispose();
         LETTERS[i] = upload(letter);
      }

      BufferedImage ravenImage = null;

      try (InputStream in = StartupAnimation.class.getResourceAsStream("/assets/clickgui/textures/raven.png")) {
         if (in != null) {
            ravenImage = ImageIO.read(in);
         }
      } catch (Exception var35) {
      }

      if (ravenImage == null) {
         ravenImage = new BufferedImage(128, 128, 2);
         Graphics2D g = ravenImage.createGraphics();
         quality(g);
         g.setColor(Color.WHITE);
         g.fillOval(18, 18, 92, 92);
         g.dispose();
      }

      imageSize = Math.max(ravenImage.getWidth(), ravenImage.getHeight());
      raven = upload(ravenImage);

      try {
         buildSeries(ravenImage);
      } catch (Exception e) {
         freq = new int[0];
      }

      BufferedImage light = new BufferedImage(256, 256, 2);

      for (int y = 0; y < 256; y++) {
         for (int x = 0; x < 256; x++) {
            double r = Math.hypot(x - 127.5, y - 127.5) / 128.0;
            int alpha = (int)(Math.pow(Math.max(0.0, 1.0 - r), 2.2) * 255.0);
            light.setRGB(x, y, alpha << 24 | 16777215);
         }
      }

      halo = upload(light);
      System.out.println("[NeoRaven] Animated Forge splash initialized (" + freq.length + " epicycles)");
   }

   private static void buildSeries(BufferedImage image) {
      int w = image.getWidth();
      int h = image.getHeight();
      boolean[] mask = new boolean[w * h];

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            mask[y * w + x] = image.getRGB(x, y) >>> 24 > 100;
         }
      }

      int[] label = new int[w * h];
      int[] stack = new int[w * h];
      int next = 1;
      int best = 0;
      int bestSize = 0;

      for (int i = 0; i < mask.length; i++) {
         if (mask[i] && label[i] == 0) {
            int top = 0;
            int count = 0;
            stack[top++] = i;
            label[i] = next;

            while (top > 0) {
               int p = stack[--top];
               count++;
               int px = p % w;
               int py = p / w;
               int[] around = new int[]{px > 0 ? p - 1 : -1, px < w - 1 ? p + 1 : -1, py > 0 ? p - w : -1, py < h - 1 ? p + w : -1};

               for (int q : around) {
                  if (q >= 0 && mask[q] && label[q] == 0) {
                     label[q] = next;
                     stack[top++] = q;
                  }
               }
            }

            if (count > bestSize) {
               bestSize = count;
               best = next;
            }

            next++;
         }
      }

      int start = -1;

      for (int i = 0; i < mask.length; i++) {
         mask[i] = label[i] == best && best != 0;
         if (mask[i] && start < 0) {
            start = i;
         }
      }

      if (start >= 0) {
         int minX = w;
         int minY = h;
         int maxX = -1;
         int maxY = -1;

         for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
               int mx = i % w;
               int my = i / w;
               minX = Math.min(minX, mx);
               maxX = Math.max(maxX, mx);
               minY = Math.min(minY, my);
               maxY = Math.max(maxY, my);
            }
         }

         offX = (minX + maxX + 1) / 2.0F - w / 2.0F;
         offY = (minY + maxY + 1) / 2.0F - h / 2.0F;
         int[] dx = new int[]{-1, -1, 0, 1, 1, 1, 0, -1};
         int[] dy = new int[]{0, -1, -1, -1, 0, 1, 1, 1};
         int sx = start % w;
         int sy = start / w;
         int x = sx;
         int y = sy;
         int dir = 0;
         List<float[]> outline = new ArrayList<>();

         for (int step = 0; step < w * h * 4; step++) {
            outline.add(new float[]{x + 0.5F - w / 2.0F - offX, y + 0.5F - h / 2.0F - offY});
            boolean moved = false;

            for (int k = 0; k < 8; k++) {
               int d = (dir + k) % 8;
               int nx = x + dx[d];
               int ny = y + dy[d];
               if (nx >= 0 && ny >= 0 && nx < w && ny < h && mask[ny * w + nx]) {
                  x = nx;
                  y = ny;
                  dir = (d + 5) % 8;
                  moved = true;
                  break;
               }
            }

            if (!moved || x == sx && y == sy && outline.size() > 2) {
               break;
            }
         }

         if (outline.size() >= 16) {
            int n = outline.size();
            float[] length = new float[n + 1];

            for (int i = 0; i < n; i++) {
               float[] a = outline.get(i);
               float[] b = outline.get((i + 1) % n);
               length[i + 1] = length[i] + (float)Math.hypot(b[0] - a[0], b[1] - a[1]);
            }

            float total = length[n];
            float[] zr = new float[512];
            float[] zi = new float[512];
            int seg = 0;

            for (int s = 0; s < 512; s++) {
               float target = total * s / 512.0F;

               while (seg < n - 1 && length[seg + 1] < target) {
                  seg++;
               }

               float span = Math.max(1.0E-4F, length[seg + 1] - length[seg]);
               float u = (target - length[seg]) / span;
               float[] a = outline.get(seg);
               float[] b = outline.get((seg + 1) % n);
               zr[s] = mix(a[0], b[0], u);
               zi[s] = mix(a[1], b[1], u);
            }

            final float[] cr = new float[512];
            final float[] ci = new float[512];

            for (int k = 0; k < 512; k++) {
               double sr = 0.0;
               double si = 0.0;

               for (int s = 0; s < 512; s++) {
                  double a = (-Math.PI * 2) * k * s / 512.0;
                  double c = Math.cos(a);
                  double sn = Math.sin(a);
                  sr += zr[s] * c - zi[s] * sn;
                  si += zr[s] * sn + zi[s] * c;
               }

               cr[k] = (float)(sr / 512.0);
               ci[k] = (float)(si / 512.0);
            }

            Integer[] order = new Integer[512];

            for (int k = 0; k < 512; k++) {
               order[k] = k;
            }

            Arrays.sort(order, new Comparator<Integer>() {
               public int compare(Integer a, Integer b) {
                  return Float.compare(cr[b] * cr[b] + ci[b] * ci[b], cr[a] * cr[a] + ci[a] * ci[a]);
               }
            });
            int terms = Math.min(110, 512);
            int[] f = new int[terms];
            float[] r = new float[terms];
            float[] i2 = new float[terms];

            for (int k = 0; k < terms; k++) {
               int idx = order[k];
               f[k] = idx <= 256 ? idx : idx - 512;
               r[k] = cr[idx];
               i2[k] = ci[idx];
            }

            float[] px = new float[721];
            float[] py = new float[721];

            for (int p = 0; p <= 720; p++) {
               double theta = (Math.PI * 2) * p / 720.0;
               double sxv = 0.0;
               double syv = 0.0;

               for (int k = 0; k < terms; k++) {
                  double a = f[k] * theta;
                  double c = Math.cos(a);
                  double sn = Math.sin(a);
                  sxv += r[k] * c - i2[k] * sn;
                  syv += r[k] * sn + i2[k] * c;
               }

               px[p] = (float)sxv;
               py[p] = (float)syv;
            }

            freq = f;
            re = r;
            im = i2;
            pathX = px;
            pathY = py;
         }
      }
   }

   private static void openingSeeds(float x, float y, float t) {
      if (!(t >= 1.15F)) {
         for (int i = 0; i < 4; i++) {
            float age = t - i * 0.055F;
            float p = emphasized(age / 0.8F);
            float a = smooth(age / 0.18F) * (1.0F - smooth((age - 0.5F) / 0.4F));
            if (!(a <= 0.003F)) {
               double angle = i * Math.PI / 2.0 - (Math.PI / 4) + (1.0F - p) * 0.35;
               float distance = mix(156.0F, 24.0F, p);
               GL11.glPushMatrix();
               GL11.glTranslatef(x + (float)Math.cos(angle) * distance, y + (float)Math.sin(angle) * distance, 0.0F);
               GL11.glRotatef((float)Math.toDegrees(angle), 0.0F, 0.0F, 1.0F);
               float width = mix(26.0F, 10.0F, p);
               roundRect(-width / 2.0F, -5.0F, width, 10.0F, 5.0F, 0.72F, a * 0.65F);
               GL11.glPopMatrix();
            }
         }
      }
   }

   private static void tonalLayers(float x, float y, float size, float radius, float t, float settle, float stacked) {
      float a = emphasized((t - 3.3F) / 0.85F);
      if (!(a <= 0.003F)) {
         for (int i = 1; i >= 0; i--) {
            float side = i == 0 ? -1.0F : 1.0F;
            float sway = (float)Math.sin(t * 0.7F + i * 1.8F);
            float angle = side * (8.0F + 5.0F * (1.0F - settle) + 3.0F * stacked + 1.5F * sway);
            float extent = size * (1.03F + 0.035F * i);
            GL11.glPushMatrix();
            GL11.glTranslatef(x + side * 5.0F * a, y + 3.0F * a, 0.0F);
            GL11.glRotatef(angle * a, 0.0F, 0.0F, 1.0F);
            roundRect(-extent / 2.0F, -extent / 2.0F, extent, extent, radius, i == 0 ? 0.105F : 0.085F, a);
            roundOutline(-extent / 2.0F, -extent / 2.0F, extent, extent, radius, 0.27F, a * 0.48F);
            GL11.glPopMatrix();
         }
      }
   }

   private static void contourMotion(float x, float y, float size, float t, float intro, float reveal) {
      float a = intro * (1.0F - reveal) * 0.32F;
      if (!(a <= 0.003F)) {
         float radius = size / 2.0F + 17.0F;
         arc(x, y, radius, radius, t * 28.0F - 110.0F, 72.0F * intro, 1.5F, a);
         arc(x, y, radius + 9.0F, radius + 9.0F, 145.0F - t * 20.0F, 42.0F * intro, 1.0F, a * 0.55F);
      }
   }

   private static void waitingParticles(float x, float y, float width, float height, float scale, float t, float pointerX, float pointerY) {
      if (t < 10.0F) {
         PARTICLES.reset();
         particleFrame = -1.0F;
      } else {
         if (!PARTICLES.active() || t < particleFrame) {
            PARTICLES.emit(x, y, width, height);
            particleFrame = t;
         }

         float targetX = x;
         float targetY = y;
         if (!Float.isNaN(pointerX) && !Float.isNaN(pointerY)) {
            targetX = pointerX;
            targetY = pointerY;
         } else if (Mouse.isCreated() && Display.isActive() && Mouse.isInsideWindow()) {
            targetX = Mouse.getX() / scale;
            targetY = (Display.getHeight() - 1 - Mouse.getY()) / scale;
         }

         PARTICLES.update(t - particleFrame, targetX, targetY, width, height);
         particleFrame = t;
         float fade = smooth(PARTICLES.age() / 0.15F);
         float emission = PARTICLES.age() / 1.2F;
         if (emission < 1.0F) {
            circle(x, y, 10.0F + emphasized(emission) * 125.0F, 1.0F, (1.0F - emission) * 0.2F);
         }

         GL11.glDisable(3553);
         GL11.glLineWidth(1.0F);
         GL11.glBegin(1);

         for (int i = 0; i < 112; i++) {
            float vx = PARTICLES.vx[i];
            float vy = PARTICLES.vy[i];
            float speed = (float)Math.sqrt(vx * vx + vy * vy);
            float tail = Math.min(0.035F, 11.0F / Math.max(1.0F, speed));
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.0F);
            GL11.glVertex2f(PARTICLES.x[i] - vx * tail, PARTICLES.y[i] - vy * tail);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, PARTICLES.brightness[i] * fade * 0.26F);
            GL11.glVertex2f(PARTICLES.x[i], PARTICLES.y[i]);
         }

         GL11.glEnd();
         GL11.glEnable(3553);
         GL11.glBindTexture(3553, halo);
         GL11.glBegin(7);

         for (int i = 0; i < 112; i++) {
            float px = PARTICLES.x[i];
            float py = PARTICLES.y[i];
            float r = PARTICLES.radius[i] * 4.0F;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, PARTICLES.brightness[i] * fade * 0.28F);
            GL11.glTexCoord2f(0.0F, 0.0F);
            GL11.glVertex2f(px - r, py - r);
            GL11.glTexCoord2f(0.0F, 1.0F);
            GL11.glVertex2f(px - r, py + r);
            GL11.glTexCoord2f(1.0F, 1.0F);
            GL11.glVertex2f(px + r, py + r);
            GL11.glTexCoord2f(1.0F, 0.0F);
            GL11.glVertex2f(px + r, py - r);
         }

         GL11.glEnd();
         GL11.glDisable(3553);
         GL11.glBegin(4);

         for (int i = 0; i < 112; i++) {
            float px = PARTICLES.x[i];
            float py = PARTICLES.y[i];
            float r = PARTICLES.radius[i];
            float twinkle = 0.88F + 0.12F * (float)Math.sin(PARTICLES.age() * 1.8F + i);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, PARTICLES.brightness[i] * fade * twinkle);

            for (int j = 0; j < 8; j++) {
               double a = j * Math.PI / 4.0;
               double b = (j + 1) * Math.PI / 4.0;
               GL11.glVertex2f(px, py);
               GL11.glVertex2f(px + (float)Math.cos(a) * r, py + (float)Math.sin(a) * r);
               GL11.glVertex2f(px + (float)Math.cos(b) * r, py + (float)Math.sin(b) * r);
            }
         }

         GL11.glEnd();
      }
   }

   private static void arc(float x, float y, float rx, float ry, float degrees, float sweep, float width, float alpha) {
      GL11.glDisable(3553);
      GL11.glLineWidth(width);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha);
      GL11.glBegin(3);

      for (int i = 0; i <= 32; i++) {
         double angle = Math.toRadians(degrees + sweep * i / 32.0F);
         GL11.glVertex2f(x + (float)Math.cos(angle) * rx, y + (float)Math.sin(angle) * ry);
      }

      GL11.glEnd();
      double start = Math.toRadians(degrees);
      double end = Math.toRadians(degrees + sweep);
      disc(x + (float)Math.cos(start) * rx, y + (float)Math.sin(start) * ry, width / 2.0F, alpha);
      disc(x + (float)Math.cos(end) * rx, y + (float)Math.sin(end) * ry, width / 2.0F, alpha);
   }

   private static void epicycles(float cx, float cy, float unit, float progress, float alpha) {
      double theta = (Math.PI * 2) * progress;
      float x = cx;
      float y = cy;
      GL11.glDisable(3553);

      for (int k = 0; k < freq.length; k++) {
         double a = freq[k] * theta;
         double c = Math.cos(a);
         double s = Math.sin(a);
         float nx = x + unit * (float)(re[k] * c - im[k] * s);
         float ny = y + unit * (float)(re[k] * s + im[k] * c);
         float radius = unit * (float)Math.hypot(re[k], im[k]);
         if (freq[k] != 0 && radius > 0.6F) {
            float weight = Math.min(1.0F, radius / 18.0F);
            circle(x, y, radius, 1.0F, alpha * (0.06F + 0.16F * weight));
            GL11.glLineWidth(1.0F);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha * (0.18F + 0.3F * weight));
            GL11.glBegin(1);
            GL11.glVertex2f(x, y);
            GL11.glVertex2f(nx, ny);
            GL11.glEnd();
         }

         x = nx;
         y = ny;
      }

      int end = Math.min(720, (int)(progress * 720.0F));
      GL11.glLineWidth(2.2F);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha * 0.95F);
      GL11.glBegin(3);

      for (int p = 0; p <= end; p++) {
         GL11.glVertex2f(cx + pathX[p] * unit, cy + pathY[p] * unit);
      }

      if (progress < 1.0F) {
         GL11.glVertex2f(x, y);
      }

      GL11.glEnd();
      if (progress < 1.0F && end > 2) {
         GL11.glLineWidth(5.0F);
         GL11.glBegin(3);

         for (int p = Math.max(0, end - 48); p <= end; p++) {
            float k = 1.0F - (end - p) / 48.0F;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha * 0.16F * k);
            GL11.glVertex2f(cx + pathX[p] * unit, cy + pathY[p] * unit);
         }

         GL11.glVertex2f(x, y);
         GL11.glEnd();
      }

      if (progress < 1.0F) {
         disc(x, y, 6.0F, alpha * 0.18F);
         disc(x, y, 2.6F, alpha);
      }
   }

   private static void background(float w, float h) {
      GL11.glDisable(3553);
      GL11.glColor4f(0.0F, 0.0F, 0.0F, 1.0F);
      GL11.glBegin(7);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glVertex2f(w, 0.0F);
      GL11.glVertex2f(w, h);
      GL11.glVertex2f(0.0F, h);
      GL11.glEnd();
   }

   private static void ripples(float x, float y, float size, float t) {
      for (int i = 0; i < 3; i++) {
         float k = (t - 3.35F - i * 0.16F) / 1.3F;
         if (k > 0.0F && k < 1.0F) {
            circle(x, y, size / 2.0F + emphasized(k) * 240.0F, 1.3F, (1.0F - k) * 0.35F);
         }
      }

      if (t > 5.6F) {
         float k = (t - 5.6F) % 3.4F / 1.8F;
         if (k < 1.0F) {
            circle(x, y, size * 0.55F + emphasized(k) * 90.0F, 1.0F, (1.0F - k) * 0.18F);
         }
      }
   }

   private static void burst(float cx, float cy, float unit, float t) {
      float k = (t - 3.3F) / 1.5F;
      if (!(k <= 0.0F) && !(k >= 1.0F) && pathX.length != 0) {
         float e = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
         GL11.glDisable(3553);
         GL11.glPointSize(2.2F);
         GL11.glBegin(0);

         for (int i = 0; i < 140; i++) {
            int p = i * 720 / 140;
            float sx = pathX[p] * unit;
            float sy = pathY[p] * unit;
            double angle = Math.atan2(sy, sx) + (rnd(i, 2) - 0.5F) * 0.7F;
            float d = (28.0F + 110.0F * rnd(i, 1)) * e;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, (1.0F - k) * (0.4F + 0.6F * rnd(i, 3)));
            GL11.glVertex2f(cx + sx + (float)Math.cos(angle) * d, cy + sy + (float)Math.sin(angle) * d);
         }

         GL11.glEnd();
      }
   }

   private static void brackets(float x, float y, float size, float t, float idle) {
      if (!(idle <= 0.01F)) {
         float half = size / 2.0F + 9.0F + 2.5F * (float)Math.sin(t * 2.2);
         float len = 13.0F * idle;
         GL11.glDisable(3553);
         GL11.glLineWidth(1.6F);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.55F * idle);

         for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
               GL11.glBegin(3);
               GL11.glVertex2f(x + sx * half, y + sy * (half - len));
               GL11.glVertex2f(x + sx * half, y + sy * half);
               GL11.glVertex2f(x + sx * (half - len), y + sy * half);
               GL11.glEnd();
            }
         }

         float s = (t - 5.4F) % 4.0F / 1.4F;
         if (t > 5.4F && s < 1.0F) {
            float inner = size / 2.0F - 6.0F;
            float ly = y - inner + 2.0F * inner * standard(s);
            float a = (float)Math.sin(Math.PI * s) * idle;
            GL11.glLineWidth(1.0F);
            GL11.glBegin(1);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.0F);
            GL11.glVertex2f(x - inner, ly);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.35F * a);
            GL11.glVertex2f(x, ly);
            GL11.glVertex2f(x, ly);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.0F);
            GL11.glVertex2f(x + inner, ly);
            GL11.glEnd();
         }
      }
   }

   private static void underline(float left, float y, float t) {
      float e = emphasized((t - 4.6F) / 0.8F);
      if (!(e <= 0.01F)) {
         roundRect(left + 2.0F, y, Math.max(2.0F, (wordWidth - 4.0F) * e), 2.0F, 1.0F, 0.85F, e * 0.45F);
         if (t > 5.4F) {
            float s = (t - 5.4F) % 2.6F / 1.2F;
            if (s < 1.0F) {
               float hx = left + 2.0F + (wordWidth - 4.0F) * standard(s);
               float a = (float)Math.sin(Math.PI * s);
               texture(halo, hx - 14.0F, y - 13.0F, 28.0F, 28.0F, a * 0.5F);
               disc(hx, y + 1.0F, 2.2F, a);
            }
         }
      }
   }

   private static float pulse(float t, float at, float length) {
      float k = (t - at) / length;
      return !(k <= 0.0F) && !(k >= 1.0F) ? (float)Math.sin(Math.PI * k) : 0.0F;
   }

   private static float rnd(int i, int salt) {
      long h = i * -7046029254386353131L ^ salt * -4658895280553007687L;
      h ^= h >>> 31;
      h *= -7723592293110705685L;
      h ^= h >>> 29;
      return (float)(h & 16777215L) / 1.6777216E7F;
   }

   private static void drawProgress(float w, float h, float t) {
      ProgressBar root = null;
      ProgressBar bar = null;
      Iterator<ProgressBar> it = ProgressManager.barIterator();

      while (it.hasNext()) {
         bar = it.next();
         if (root == null) {
            root = bar;
         }
      }

      float local = 0.0F;
      if (root != null) {
         float nested = bar == root ? 0.0F : clamp((float)bar.getStep() / Math.max(1, bar.getSteps()));
         local = clamp((root.getStep() + nested) / Math.max(1, root.getSteps()));
      }

      float target = completing ? 1.0F : PROGRESS.sample(local, System.nanoTime());
      float appear = completing ? 1.0F : emphasized((t - 0.3F) / 0.8F);
      if (!(appear <= 0.01F)) {
         float width = 360.0F;
         float stroke = 4.0F;
         float wavelength = 24.0F;
         float left = w / 2.0F - 180.0F;
         float centerY = h - 88.0F + 8.0F * (1.0F - appear) + 2.0F;
         float startX = left + 2.0F;
         float endX = left + 360.0F - 2.0F;
         target = Math.max(target, shownProgress);
         shownProgress = completing ? 1.0F : shownProgress + (target - shownProgress) * 0.12F;
         roundRect(left, centerY - 2.0F, 360.0F, 4.0F, 2.0F, 0.16F, appear);
         float span = (endX - startX) * shownProgress;
         if (span > 0.5F) {
            waveRibbon(startX, startX + span, centerY, 4.0F, 4.0F * wavyAmplitude(shownProgress), 24.0F, t, appear);
         }
      }
   }

   private static float wavyAmplitude(float progress) {
      if (progress <= 0.1F || progress >= 0.95F) {
         return 0.0F;
      } else if (progress < 0.16F) {
         return (progress - 0.1F) / 0.06F;
      } else {
         return progress > 0.88F ? (0.95F - progress) / 0.07F : 1.0F;
      }
   }

   private static void waveRibbon(float fromX, float toX, float centerY, float stroke, float amplitude, float wavelength, float t, float alpha) {
      float half = stroke * 0.5F;
      float k = (float) (Math.PI * 2) / wavelength;
      float phase = t * (float) (Math.PI * 2);
      int steps = Math.max(12, (int)Math.ceil((toX - fromX) / 2.0F));
      GL11.glDisable(3553);
      GL11.glColor4f(0.95F, 0.95F, 0.95F, alpha);
      GL11.glBegin(5);

      for (int i = 0; i <= steps; i++) {
         float x = fromX + (toX - fromX) * i / steps;
         float angle = (x - fromX) * k - phase;
         float y = centerY + amplitude * (float)Math.sin(angle);
         float slope = amplitude * k * (float)Math.cos(angle);
         float normal = (float)Math.sqrt(slope * slope + 1.0F);
         GL11.glVertex2f(x - slope / normal * half, y + half / normal);
         GL11.glVertex2f(x + slope / normal * half, y - half / normal);
      }

      GL11.glEnd();
      discShade(fromX, centerY + amplitude * (float)Math.sin(-phase), half, 0.95F, alpha);
      float endAngle = (toX - fromX) * k - phase;
      discShade(toX, centerY + amplitude * (float)Math.sin(endAngle), half, 0.95F, alpha);
   }

   private static void roundRect(float x, float y, float w, float h, float r, float grey, float alpha) {
      r = Math.min(r, Math.min(w, h) / 2.0F);
      GL11.glDisable(3553);
      GL11.glColor4f(grey, grey, grey, alpha);
      GL11.glBegin(6);
      GL11.glVertex2f(x + w / 2.0F, y + h / 2.0F);
      roundCorners(x, y, w, h, r);
      GL11.glVertex2f(x + w - r, y);
      GL11.glEnd();
   }

   private static void roundOutline(float x, float y, float w, float h, float r, float grey, float alpha) {
      r = Math.min(r, Math.min(w, h) / 2.0F);
      GL11.glDisable(3553);
      GL11.glLineWidth(1.0F);
      GL11.glColor4f(grey, grey, grey, alpha);
      GL11.glBegin(2);
      roundCorners(x, y, w, h, r);
      GL11.glEnd();
   }

   private static void roundCorners(float x, float y, float w, float h, float r) {
      corner(x + w - r, y + r, r, -90.0F, 0.0F);
      corner(x + w - r, y + h - r, r, 0.0F, 90.0F);
      corner(x + r, y + h - r, r, 90.0F, 180.0F);
      corner(x + r, y + r, r, 180.0F, 270.0F);
   }

   private static void corner(float cx, float cy, float r, float from, float to) {
      for (int i = 0; i <= 10; i++) {
         double a = Math.toRadians(from + (to - from) * i / 10.0F);
         GL11.glVertex2f(cx + (float)Math.cos(a) * r, cy + (float)Math.sin(a) * r);
      }
   }

   private static void circle(float x, float y, float radius, float width, float alpha) {
      GL11.glDisable(3553);
      GL11.glLineWidth(width);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha);
      int segments = Math.max(16, Math.min(64, (int)(radius * 1.5F)));
      GL11.glBegin(2);

      for (int i = 0; i < segments; i++) {
         double a = i * Math.PI * 2.0 / segments;
         GL11.glVertex2f(x + (float)Math.cos(a) * radius, y + (float)Math.sin(a) * radius);
      }

      GL11.glEnd();
   }

   private static void disc(float x, float y, float radius, float alpha) {
      discShade(x, y, radius, 1.0F, alpha);
   }

   private static void discShade(float x, float y, float radius, float grey, float alpha) {
      GL11.glDisable(3553);
      GL11.glColor4f(grey, grey, grey, alpha);
      GL11.glBegin(6);
      GL11.glVertex2f(x, y);

      for (int i = 0; i <= 24; i++) {
         double a = i * Math.PI * 2.0 / 24.0;
         GL11.glVertex2f(x + (float)Math.cos(a) * radius, y + (float)Math.sin(a) * radius);
      }

      GL11.glEnd();
   }

   private static void quality(Graphics2D g) {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
   }

   private static void texture(int id, float x, float y, float w, float h, float alpha) {
      if (id != 0 && !(alpha <= 0.003F)) {
         GL11.glEnable(3553);
         GL11.glBindTexture(3553, id);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha);
         GL11.glBegin(7);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(x, y);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(x, y + h);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(x + w, y + h);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(x + w, y);
         GL11.glEnd();
      }
   }

   private static int upload(BufferedImage image) {
      int id = GL11.glGenTextures();
      ByteBuffer bytes = BufferUtils.createByteBuffer(image.getWidth() * image.getHeight() * 4);

      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            int c = image.getRGB(x, y);
            bytes.put((byte)(c >> 16)).put((byte)(c >> 8)).put((byte)c).put((byte)(c >> 24));
         }
      }

      ((Buffer)bytes).flip();
      GL11.glBindTexture(3553, id);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexImage2D(3553, 0, 6408, image.getWidth(), image.getHeight(), 0, 6408, 5121, bytes);
      return id;
   }

   public static void finish() {
      if (!finished && started != 0L && Display.isCreated()) {
         completing = true;

         try {
            draw();
            Display.update();
         } finally {
            completing = false;
         }
      }

      finished = true;

      for (int texture : LETTERS) {
         if (texture != 0) {
            GL11.glDeleteTextures(texture);
         }
      }

      Arrays.fill(LETTERS, 0);

      for (int texture : new int[]{raven, halo}) {
         if (texture != 0) {
            GL11.glDeleteTextures(texture);
         }
      }

      halo = 0;
      raven = 0;
   }

   private static float emphasized(float t) {
      return bezier(t, 0.05F, 0.7F, 0.1F, 1.0F);
   }

   private static float standard(float t) {
      return bezier(t, 0.2F, 0.0F, 0.0F, 1.0F);
   }

   private static float smooth(float t) {
      t = clamp(t);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float bezier(float t, float x1, float y1, float x2, float y2) {
      t = clamp(t);
      if (!(t <= 0.0F) && !(t >= 1.0F)) {
         float lo = 0.0F;
         float hi = 1.0F;
         float u = t;

         for (int i = 0; i < 22; i++) {
            u = (lo + hi) / 2.0F;
            float x = cubic(u, x1, x2);
            if (x < t) {
               lo = u;
            } else {
               hi = u;
            }
         }

         return cubic(u, y1, y2);
      } else {
         return t;
      }
   }

   private static float cubic(float u, float p1, float p2) {
      float v = 1.0F - u;
      return 3.0F * v * v * u * p1 + 3.0F * v * u * u * p2 + u * u * u;
   }

   private static float clamp(float t) {
      return Math.max(0.0F, Math.min(1.0F, t));
   }

   private static float mix(float a, float b, float t) {
      return a + (b - a) * t;
   }
}
