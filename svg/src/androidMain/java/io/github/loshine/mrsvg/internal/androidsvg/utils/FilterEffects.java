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
   private static class  ColorSpace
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
      int    outA = (int) (clamp01(m[15]*r + m[16]*g + m[17]*b + m[18]*a + m[19]) * 255 + 0.5f);
      if (outA == 0)
         return 0;
      return outA << 24
             | cs.encode(m[0]*r + m[1]*g + m[2]*b + m[3]*a + m[4]) << 16
             | cs.encode(m[5]*r + m[6]*g + m[7]*b + m[8]*a + m[9]) << 8
             | cs.encode(m[10]*r + m[11]*g + m[12]*b + m[13]*a + m[14]);
   }


   //==============================================================================
   // feGaussianBlur


   /*
    * Blurs an image. Pixels beyond its edges count as transparent. The deviations are in pixels.
    */
   static int[]  gaussianBlur(int[] src, int width, int height, float deviationX, float deviationY, boolean linearRGB)
   {
      if (deviationX <= 0f && deviationY <= 0f)
         return src;

      ColorSpace  cs = ColorSpace.of(linearRGB);

      // Premultiplied pixels, with 16 bits per component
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

      if (deviationX > 0f) {
         LineBlur  blur = new LineBlur(width, deviationX);
         for (int y = 0; y < height; y++)
            blur.apply(image, y * width, 1);
      }
      if (deviationY > 0f) {
         LineBlur  blur = new LineBlur(height, deviationY);
         for (int x = 0; x < width; x++)
            blur.apply(image, x, width);
      }

      int[]  dst = new int[src.length];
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


   // Blurs rows or columns of an image, one at a time.
   private static class  LineBlur
   {
      private final int      length;
      private final float[]  kernel;   // Half of a symmetric kernel, or null when using box blurs
      private final int      boxSize;

      private int[]  line;      // Four components per pixel
      private int[]  scratch;


      LineBlur(int length, float deviation)
      {
         this.length = length;
         this.line = new int[length * 4];
         this.scratch = new int[length * 4];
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

         for (int i = 0, p = start; i < length; i++, p += step)
            image[p] = pack(line[i*4], line[i*4 + 1], line[i*4 + 2], line[i*4 + 3]);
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


      private void  swap()
      {
         int[]  t = line;
         line = scratch;
         scratch = t;
      }
   }
}
