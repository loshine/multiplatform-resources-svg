package io.github.loshine.mrsvg.internal.androidsvg.utils;

import android.graphics.Rect;

/*
 * Pixel operations for <feTurbulence>. Not part of upstream AndroidSVG.
 *
 * Generates Perlin noise. The random number generator and the lattice are defined by the
 * specification, so that every implementation gives the same result.
 */
final class TurbulenceEffect
{
   private static final int  LATTICE_SIZE = 256;
   private static final int  LATTICE_MASK = LATTICE_SIZE - 1;

   // Parameters of the random number generator
   private static final int  RANDOM_M = Integer.MAX_VALUE;
   private static final int  RANDOM_A = 16807;

   private final int[]      lattice = new int[LATTICE_SIZE];
   private final float[][]  gradientX = new float[4][LATTICE_SIZE];   // By channel, in the order R, G, B, A
   private final float[][]  gradientY = new float[4][LATTICE_SIZE];

   private final float    frequencyX, frequencyY;
   private final int      octaves;
   private final boolean  isFractalNoise;

   private long  random;


   TurbulenceEffect(int seed, float frequencyX, float frequencyY, int octaves, boolean isFractalNoise)
   {
      this.frequencyX = frequencyX;
      this.frequencyY = frequencyY;
      this.octaves = octaves;
      this.isFractalNoise = isFractalNoise;

      random = (seed <= 0) ? -(long) (seed % (RANDOM_M - 1)) + 1 : Math.min(seed, RANDOM_M - 1);
      for (int channel = 0; channel < 4; channel++) {
         for (int i = 0; i < LATTICE_SIZE; i++) {
            float  x = (nextRandom() % (2 * LATTICE_SIZE) - LATTICE_SIZE) / (float) LATTICE_SIZE;
            float  y = (nextRandom() % (2 * LATTICE_SIZE) - LATTICE_SIZE) / (float) LATTICE_SIZE;
            float  length = (float) Math.sqrt(x*x + y*y);
            gradientX[channel][i] = (length > 0f) ? x / length : 0f;
            gradientY[channel][i] = (length > 0f) ? y / length : 0f;
         }
      }

      for (int i = 0; i < LATTICE_SIZE; i++)
         lattice[i] = i;
      for (int i = LATTICE_SIZE - 1; i > 0; i--) {
         int  j = nextRandom() % LATTICE_SIZE;
         int  t = lattice[i];
         lattice[i] = lattice[j];
         lattice[j] = t;
      }
   }


   private int  nextRandom()
   {
      random = random * RANDOM_A % RANDOM_M;
      return (int) random;
   }


   int[]  render(int width, int height, Rect area, FilterElements.FilterUnits units, boolean linearRGB)
   {
      FilterEffects.ColorSpace  cs = FilterEffects.ColorSpace.of(linearRGB);
      int[]    dst = new int[width * height];
      float[]  noise = new float[4];
      for (int y = area.top; y < area.bottom; y++) {
         float  userY = (y + 0.5f + units.originY) / units.scaleY;
         for (int x = area.left; x < area.right; x++) {
            float  userX = (x + 0.5f + units.originX) / units.scaleX;
            evaluate(userX, userY, noise);
            int  a = FilterEffects.toByte(noise[3]);
            if (a != 0)
               dst[y * width + x] = a << 24 | cs.encode(noise[0]) << 16 | cs.encode(noise[1]) << 8 | cs.encode(noise[2]);
         }
      }
      return dst;
   }


   private void  evaluate(float x, float y, float[] result)
   {
      float  vx = (x + 0.5f) * frequencyX;
      float  vy = (y + 0.5f) * frequencyY;
      float  amplitude = 1f;
      result[0] = result[1] = result[2] = result[3] = 0f;

      for (int octave = 0; octave < octaves; octave++)
      {
         float  floorX = (float) Math.floor(vx);
         float  floorY = (float) Math.floor(vy);
         float  fx = vx - floorX;
         float  fy = vy - floorY;
         // Converting through long makes the coordinates of high octaves wrap around instead of saturating
         int    ix = (int) (long) floorX;
         int    iy = (int) (long) floorY;
         int    left = lattice[ix & LATTICE_MASK];
         int    right = lattice[(ix + 1) & LATTICE_MASK];
         int    topLeft = lattice[(left + iy) & LATTICE_MASK];
         int    topRight = lattice[(right + iy) & LATTICE_MASK];
         int    bottomLeft = lattice[(left + iy + 1) & LATTICE_MASK];
         int    bottomRight = lattice[(right + iy + 1) & LATTICE_MASK];
         float  sx = fx * fx * (3 - 2 * fx);
         float  sy = fy * fy * (3 - 2 * fy);

         for (int channel = 0; channel < 4; channel++)
         {
            float[]  gx = gradientX[channel];
            float[]  gy = gradientY[channel];
            float    top = lerp(fx * gx[topLeft] + fy * gy[topLeft],
                                (fx - 1) * gx[topRight] + fy * gy[topRight], sx);
            float    bottom = lerp(fx * gx[bottomLeft] + (fy - 1) * gy[bottomLeft],
                                   (fx - 1) * gx[bottomRight] + (fy - 1) * gy[bottomRight], sx);
            float    noise = lerp(top, bottom, sy);
            result[channel] += (isFractalNoise ? noise : Math.abs(noise)) * amplitude;
         }

         vx *= 2;
         vy *= 2;
         amplitude /= 2;
      }

      if (isFractalNoise) {
         for (int channel = 0; channel < 4; channel++)
            result[channel] = (result[channel] + 1) / 2;
      }
   }


   private static float  lerp(float a, float b, float t)
   {
      return a + t * (b - a);
   }
}
