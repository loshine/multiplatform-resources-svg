package io.github.loshine.mrsvg.internal.androidsvg.utils;

/*
 * Pixel operations for the supported filter primitives. Not part of upstream AndroidSVG.
 *
 * Images are arrays of non-premultiplied sRGB ARGB pixels, as used by Bitmap.getPixels(). They are
 * processed in software so that results don't depend on the API level or the type of canvas.
 */
final class FilterEffects
{
   private static final float  HUE_RED   = 0.213f;
   private static final float  HUE_GREEN = 0.715f;
   private static final float  HUE_BLUE  = 0.072f;

   // Below this standard deviation, box blurs are too coarse to approximate a gaussian.
   private static final float  MIN_BOX_BLUR_DEVIATION = 2f;

   // Precision of the intermediate values while blurring.
   private static final int    MAX_16 = 0xffff;

   private FilterEffects() {}


   // Conversion tables between 8 bit colour components and the 0..1 range of a colour space.
   static class  ColorSpace
   {
      static final ColorSpace  SRGB = new ColorSpace(false);
      static final ColorSpace  LINEAR_RGB = new ColorSpace(true);

      private static final int  ENCODE_MAX = 4095;

      final float[]  decode = new float[256];
      final int[]    encode = new int[ENCODE_MAX + 1];

      private ColorSpace(boolean linear)
      {
         for (int i = 0; i < decode.length; i++) {
            double  v = i / 255d;
            decode[i] = (float) (!linear ? v : (v <= 0.04045) ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
         }
         for (int i = 0; i < encode.length; i++) {
            double  v = i / (double) ENCODE_MAX;
            if (linear)
               v = (v <= 0.0031308) ? v * 12.92 : 1.055 * Math.pow(v, 1 / 2.4) - 0.055;
            encode[i] = (int) (v * 255 + 0.5);
         }
      }

      static ColorSpace  of(boolean linear)
      {
         return linear ? LINEAR_RGB : SRGB;
      }

      int  encode(float v)
      {
         return encode[(int) (clamp01(v) * ENCODE_MAX + 0.5f)];
      }
   }


   private static float  clamp01(float v)
   {
      return Math.max(0f, Math.min(1f, v));
   }


   static int  toByte(float v)
   {
      return (int) (clamp01(v) * 255 + 0.5f);
   }


   static int  fromPremultiplied(float a, float r, float g, float b, ColorSpace cs)
   {
      int  a8 = toByte(a);
      if (a8 == 0)
         return 0;
      return a8 << 24 | cs.encode(r / a) << 16 | cs.encode(g / a) << 8 | cs.encode(b / a);
   }


   //==============================================================================
   // Inputs and subregions


   static int[]  sourceAlpha(int[] src)
   {
      int[]  dst = new int[src.length];
      for (int i = 0; i < src.length; i++)
         dst[i] = src[i] & 0xff000000;
      return dst;
   }


   /*
    * Returns the image with everything outside the given rectangle made transparent.
    */
   static int[]  crop(int[] src, int width, int height, int left, int top, int right, int bottom)
   {
      if (left <= 0 && top <= 0 && right >= width && bottom >= height)
         return src;
      int[]  dst = new int[src.length];
      int    x = Math.max(left, 0);
      int    count = Math.min(right, width) - x;
      if (count > 0) {
         for (int y = Math.max(top, 0); y < Math.min(bottom, height); y++)
            System.arraycopy(src, y * width + x, dst, y * width + x, count);
      }
      return dst;
   }


   //==============================================================================
   // feColorMatrix


   static float[]  identityMatrix()
   {
      return new float[] {1, 0, 0, 0, 0,
                          0, 1, 0, 0, 0,
                          0, 0, 1, 0, 0,
                          0, 0, 0, 1, 0};
   }


   static float[]  saturateMatrix(float s)
   {
      return new float[] {HUE_RED + (1-HUE_RED)*s, HUE_GREEN * (1-s),             HUE_BLUE * (1-s),            0, 0,
                          HUE_RED * (1-s),         HUE_GREEN + (1-HUE_GREEN)*s,   HUE_BLUE * (1-s),            0, 0,
                          HUE_RED * (1-s),         HUE_GREEN * (1-s),             HUE_BLUE + (1-HUE_BLUE)*s,   0, 0,
                          0,                       0,                             0,                           1, 0};
   }


   static float[]  hueRotateMatrix(float degrees)
   {
      float  c = (float) Math.cos(Math.toRadians(degrees));
      float  s = (float) Math.sin(Math.toRadians(degrees));
      return new float[] {
            HUE_RED + c*(1-HUE_RED) - s*HUE_RED,   HUE_GREEN - c*HUE_GREEN - s*HUE_GREEN,     HUE_BLUE - c*HUE_BLUE + s*(1-HUE_BLUE),   0, 0,
            HUE_RED - c*HUE_RED + s*0.143f,        HUE_GREEN + c*(1-HUE_GREEN) + s*0.140f,    HUE_BLUE - c*HUE_BLUE - s*0.283f,         0, 0,
            HUE_RED - c*HUE_RED - s*(1-HUE_RED),   HUE_GREEN - c*HUE_GREEN + s*HUE_GREEN,     HUE_BLUE + c*(1-HUE_BLUE) + s*HUE_BLUE,   0, 0,
            0,                                     0,                                         0,                                        1, 0};
   }


   static float[]  luminanceToAlphaMatrix()
   {
      float[]  m = new float[20];
      m[15] = SVGAndroidRenderer.LUMINANCE_TO_ALPHA_RED;
      m[16] = SVGAndroidRenderer.LUMINANCE_TO_ALPHA_GREEN;
      m[17] = SVGAndroidRenderer.LUMINANCE_TO_ALPHA_BLUE;
      return m;
   }


   static int[]  colorMatrix(int[] src, float[] m, boolean linearRGB)
   {
      ColorSpace  cs = ColorSpace.of(linearRGB);
      int[]  dst = new int[src.length];
      int    lastIn = 0;
      int    lastOut = applyMatrix(lastIn, m, cs);
      for (int i = 0; i < src.length; i++) {
         if (src[i] != lastIn) {  // Runs of equal pixels are common in vector graphics
            lastIn = src[i];
            lastOut = applyMatrix(lastIn, m, cs);
         }
         dst[i] = lastOut;
      }
      return dst;
   }


   private static int  applyMatrix(int argb, float[] m, ColorSpace cs)
   {
      float  a = (argb >>> 24) / 255f;
      float  r = cs.decode[(argb >> 16) & 0xff];
      float  g = cs.decode[(argb >> 8) & 0xff];
      float  b = cs.decode[argb & 0xff];
      int    outA = toByte(m[15]*r + m[16]*g + m[17]*b + m[18]*a + m[19]);
      if (outA == 0)
         return 0;
      return outA << 24
             | cs.encode(m[0]*r + m[1]*g + m[2]*b + m[3]*a + m[4]) << 16
             | cs.encode(m[5]*r + m[6]*g + m[7]*b + m[8]*a + m[9]) << 8
             | cs.encode(m[10]*r + m[11]*g + m[12]*b + m[13]*a + m[14]);
   }


   //==============================================================================
   // feComponentTransfer


   interface TransferFunction
   {
      float  apply(float v);
   }


   /*
    * The functions are for the channels R, G, B and A. Those that are null leave the channel unchanged.
    */
   static int[]  componentTransfer(int[] src, TransferFunction[] functions, boolean linearRGB)
   {
      ColorSpace  cs = ColorSpace.of(linearRGB);
      int[][]     tables = new int[4][256];
      for (int i = 0; i < 256; i++) {
         for (int c = 0; c < 3; c++)
            tables[c][i] = (functions[c] != null) ? cs.encode(functions[c].apply(cs.decode[i])) : i;
         tables[3][i] = (functions[3] != null) ? toByte(functions[3].apply(i / 255f)) : i;
      }

      int[]  dst = new int[src.length];
      for (int i = 0; i < src.length; i++) {
         int  p = src[i];
         int  a = tables[3][p >>> 24];
         if (a != 0)
            dst[i] = a << 24 | tables[0][(p >> 16) & 0xff] << 16 | tables[1][(p >> 8) & 0xff] << 8 | tables[2][p & 0xff];
      }
      return dst;
   }


   //==============================================================================
   // feBlend, feComposite and feMerge


   /*
    * Combines the premultiplied components of a source pixel and the pixel it is placed on. The
    * alpha component is calculated in the same way, by passing the alphas as the components.
    */
   interface Combiner
   {
      float  combine(float src, float dst, float srcAlpha, float dstAlpha);
   }

   static final Combiner  OVER     = (s, d, sa, da) -> s + d * (1 - sa);
   static final Combiner  IN       = (s, d, sa, da) -> s * da;
   static final Combiner  OUT      = (s, d, sa, da) -> s * (1 - da);
   static final Combiner  ATOP     = (s, d, sa, da) -> s * da + d * (1 - sa);
   static final Combiner  XOR      = (s, d, sa, da) -> s * (1 - da) + d * (1 - sa);
   static final Combiner  MULTIPLY = (s, d, sa, da) -> s * (1 - da) + d * (1 - sa) + s * d;
   static final Combiner  SCREEN   = (s, d, sa, da) -> s + d - s * d;
   static final Combiner  DARKEN   = (s, d, sa, da) -> s + d - Math.max(s * da, d * sa);
   static final Combiner  LIGHTEN  = (s, d, sa, da) -> s + d - Math.min(s * da, d * sa);

   static Combiner  arithmetic(float k1, float k2, float k3, float k4)
   {
      return (s, d, sa, da) -> clamp01(k1 * s * d + k2 * s + k3 * d + k4);
   }


   static int[]  combine(int[] src, int[] dst, Combiner combiner, boolean linearRGB)
   {
      ColorSpace  cs = ColorSpace.of(linearRGB);
      int[]  out = new int[src.length];
      int    lastSrc = 0;
      int    lastDst = 0;
      int    lastOut = combinePixel(lastSrc, lastDst, combiner, cs);
      for (int i = 0; i < src.length; i++) {
         if (src[i] != lastSrc || dst[i] != lastDst) {
            lastSrc = src[i];
            lastDst = dst[i];
            lastOut = combinePixel(lastSrc, lastDst, combiner, cs);
         }
         out[i] = lastOut;
      }
      return out;
   }


   private static int  combinePixel(int src, int dst, Combiner combiner, ColorSpace cs)
   {
      float  sa = (src >>> 24) / 255f;
      float  da = (dst >>> 24) / 255f;
      float  a = combiner.combine(sa, da, sa, da);
      float  r = combiner.combine(cs.decode[(src >> 16) & 0xff] * sa, cs.decode[(dst >> 16) & 0xff] * da, sa, da);
      float  g = combiner.combine(cs.decode[(src >> 8) & 0xff] * sa, cs.decode[(dst >> 8) & 0xff] * da, sa, da);
      float  b = combiner.combine(cs.decode[src & 0xff] * sa, cs.decode[dst & 0xff] * da, sa, da);
      return fromPremultiplied(a, r, g, b, cs);
   }


   //==============================================================================
   // feOffset and feDisplacementMap


   static int[]  offset(int[] src, int width, int height, int dx, int dy)
   {
      if (dx == 0 && dy == 0)
         return src;
      int[]  dst = new int[src.length];
      if (Math.abs((long) dx) >= width || Math.abs((long) dy) >= height)
         return dst;
      int  count = width - Math.abs(dx);
      for (int y = Math.max(dy, 0); y < Math.min(height, height + dy); y++)
         System.arraycopy(src, (y - dy) * width + Math.max(-dx, 0), dst, y * width + Math.max(dx, 0), count);
      return dst;
   }


   /*
    * Moves pixels by up to half the scale, depending on the colours of a map. The channels are given as
    * their position within an ARGB value.
    */
   static int[]  displace(int[] src, int[] map, int width, int height, float scaleX, float scaleY,
                          int channelX, int channelY, boolean linearRGB)
   {
      ColorSpace  cs = ColorSpace.of(linearRGB);
      float[]  tableX = (channelX == 24) ? ColorSpace.SRGB.decode : cs.decode;  // Alpha is always linear
      float[]  tableY = (channelY == 24) ? ColorSpace.SRGB.decode : cs.decode;
      int[]    dst = new int[src.length];
      for (int y = 0, i = 0; y < height; y++) {
         for (int x = 0; x < width; x++, i++) {
            int    p = map[i];
            float  fromX = x + 0.5f + scaleX * (tableX[(p >>> channelX) & 0xff] - 0.5f);
            float  fromY = y + 0.5f + scaleY * (tableY[(p >>> channelY) & 0xff] - 0.5f);
            if (fromX >= 0f && fromX < width && fromY >= 0f && fromY < height)
               dst[i] = src[(int) fromY * width + (int) fromX];
         }
      }
      return dst;
   }


   //==============================================================================
   // Filters that process rows and columns independently


   // Converts to premultiplied pixels with 16 bits per component
   private static long[]  premultiply(int[] src, ColorSpace cs)
   {
      long[]  image = new long[src.length];
      for (int i = 0; i < src.length; i++) {
         int  p = src[i];
         int  a = (p >>> 24) * 257;
         if (a != 0) {
            image[i] = pack(a,
                            (int) (cs.decode[(p >> 16) & 0xff] * a + 0.5f),
                            (int) (cs.decode[(p >> 8) & 0xff] * a + 0.5f),
                            (int) (cs.decode[p & 0xff] * a + 0.5f));
         }
      }
      return image;
   }


   private static int[]  unpremultiply(long[] image, ColorSpace cs)
   {
      int[]  dst = new int[image.length];
      for (int i = 0; i < dst.length; i++) {
         long  p = image[i];
         int   a = (int) (p >>> 48);
         int   a8 = (a + 128) / 257;
         if (a8 != 0) {
            float  scale = 1f / a;
            dst[i] = a8 << 24
                     | cs.encode(((p >>> 32) & MAX_16) * scale) << 16
                     | cs.encode(((p >>> 16) & MAX_16) * scale) << 8
                     | cs.encode((p & MAX_16) * scale);
         }
      }
      return dst;
   }


   private static long  pack(int a, int r, int g, int b)
   {
      return (long) a << 48 | (long) r << 32 | (long) g << 16 | b;
   }


   // Applies the filters to all rows and all columns. Either can be null.
   private static int[]  filterLines(int[] src, int width, int height, LineFilter rows, LineFilter columns, boolean linearRGB)
   {
      if (rows == null && columns == null)
         return src;

      ColorSpace  cs = ColorSpace.of(linearRGB);
      long[]      image = premultiply(src, cs);
      if (rows != null) {
         for (int y = 0; y < height; y++)
            rows.apply(image, y * width, 1);
      }
      if (columns != null) {
         for (int x = 0; x < width; x++)
            columns.apply(image, x, width);
      }
      return unpremultiply(image, cs);
   }


   private static abstract class  LineFilter
   {
      final int  length;

      int[]  line;      // Four components per pixel
      int[]  scratch;   // Same size, for the result


      LineFilter(int length)
      {
         this.length = length;
         this.line = new int[length * 4];
         this.scratch = new int[length * 4];
      }


      // Replaces the content of the line. A fully transparent line is always left as it is.
      abstract void  process();


      void  apply(long[] image, int start, int step)
      {
         long  any = 0;
         for (int i = 0, p = start; i < length; i++, p += step) {
            long  v = image[p];
            any |= v;
            line[i*4]     = (int) (v >>> 48);
            line[i*4 + 1] = (int) (v >>> 32) & MAX_16;
            line[i*4 + 2] = (int) (v >>> 16) & MAX_16;
            line[i*4 + 3] = (int) v & MAX_16;
         }
         if (any == 0)
            return;

         process();

         for (int i = 0, p = start; i < length; i++, p += step)
            image[p] = pack(line[i*4], line[i*4 + 1], line[i*4 + 2], line[i*4 + 3]);
      }


      void  swap()
      {
         int[]  t = line;
         line = scratch;
         scratch = t;
      }
   }


   //==============================================================================
   // feMorphology


   /*
    * Replaces each component with the maximum or minimum of those within a rectangle around it.
    */
   static int[]  morphology(int[] src, int width, int height, boolean isDilate, int radiusX, int radiusY, boolean linearRGB)
   {
      return filterLines(src, width, height,
                         (radiusX > 0) ? new LineMorphology(width, radiusX, isDilate) : null,
                         (radiusY > 0) ? new LineMorphology(height, radiusY, isDilate) : null,
                         linearRGB);
   }


   private static class  LineMorphology extends LineFilter
   {
      private final int      radius;
      private final boolean  isDilate;
      private final int[]    candidates;   // Positions that can still become the extreme, in order of preference


      LineMorphology(int length, int radius, boolean isDilate)
      {
         super(length);
         this.radius = Math.min(radius, length);
         this.isDilate = isDilate;
         this.candidates = new int[length];
      }


      @Override
      void  process()
      {
         for (int c = 0; c < 4; c++) {
            int  first = 0;
            int  end = 0;
            for (int i = -radius; i < length; i++) {
               int  entering = i + radius;
               if (entering < length) {
                  int  v = line[entering*4 + c];
                  while (end > first && isReplacedBy(line[candidates[end - 1]*4 + c], v))
                     end--;
                  candidates[end++] = entering;
               }
               if (i < 0)
                  continue;
               while (candidates[first] < i - radius)
                  first++;
               // Pixels beyond the edges are transparent
               boolean  touchesEdge = (i - radius < 0 || i + radius >= length);
               scratch[i*4 + c] = (!isDilate && touchesEdge) ? 0 : line[candidates[first]*4 + c];
            }
         }
         swap();
      }


      private boolean  isReplacedBy(int current, int entering)
      {
         return isDilate ? current <= entering : current >= entering;
      }
   }


   //==============================================================================
   // feGaussianBlur


   /*
    * Blurs an image. Pixels beyond its edges count as transparent. The deviations are in pixels.
    */
   static int[]  gaussianBlur(int[] src, int width, int height, float deviationX, float deviationY, boolean linearRGB)
   {
      return filterLines(src, width, height,
                         (deviationX > 0f) ? new LineBlur(width, deviationX) : null,
                         (deviationY > 0f) ? new LineBlur(height, deviationY) : null,
                         linearRGB);
   }


   private static class  LineBlur extends LineFilter
   {
      private final float[]  kernel;   // Half of a symmetric kernel, or null when using box blurs
      private final int      boxSize;


      LineBlur(int length, float deviation)
      {
         super(length);
         if (deviation < MIN_BOX_BLUR_DEVIATION) {
            this.boxSize = 0;
            this.kernel = halfKernel(deviation);
         } else {
            // Three successive box blurs of this size approximate the gaussian, as suggested by the specification.
            // Boxes wider than twice the line already cover all of it from any position.
            this.boxSize = (int) (Math.min(deviation, length * 2f + 2f) * 3 * Math.sqrt(2 * Math.PI) / 4 + 0.5);
            this.kernel = null;
         }
      }


      private static float[]  halfKernel(float deviation)
      {
         float[]  k = new float[(int) Math.ceil(deviation * 3) + 1];
         float    sum = 0f;
         for (int i = 0; i < k.length; i++) {
            k[i] = (float) Math.exp(-(i * i) / (2 * deviation * deviation));
            sum += (i == 0) ? k[i] : 2 * k[i];
         }
         for (int i = 0; i < k.length; i++)
            k[i] /= sum;
         return k;
      }


      @Override
      void  process()
      {
         if (kernel != null) {
            convolve();
         } else {
            // An even sized box can't be centred on a pixel, so the first two are offset in opposite directions
            int  half = boxSize / 2;
            int  odd = boxSize & 1;
            box(half, half - 1 + odd);
            box(half - 1 + odd, half);
            box(half, half);
         }
      }


      private void  convolve()
      {
         for (int i = 0; i < line.length; i++) {
            float  sum = line[i] * kernel[0];
            for (int k = 1; k < kernel.length; k++) {
               int  before = i - k*4;
               int  after = i + k*4;
               if (before >= 0)
                  sum += line[before] * kernel[k];
               if (after < line.length)
                  sum += line[after] * kernel[k];
            }
            scratch[i] = Math.min(MAX_16, (int) (sum + 0.5f));
         }
         swap();
      }


      // Replaces each pixel with the average of itself and the given number of pixels to either side
      private void  box(int before, int after)
      {
         int  size = before + after + 1;
         for (int c = 0; c < 4; c++) {
            long  sum = 0;
            for (int i = 0; i < Math.min(after, length); i++)
               sum += line[i*4 + c];
            for (int i = 0; i < length; i++) {
               int  entering = i + after;
               int  leaving = i - before - 1;
               if (entering < length)
                  sum += line[entering*4 + c];
               if (leaving >= 0)
                  sum -= line[leaving*4 + c];
               scratch[i*4 + c] = (int) ((sum + size/2) / size);
            }
         }
         swap();
      }
   }
}
