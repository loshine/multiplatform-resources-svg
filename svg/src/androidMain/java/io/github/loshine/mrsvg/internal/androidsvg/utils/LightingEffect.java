package io.github.loshine.mrsvg.internal.androidsvg.utils;

import android.graphics.Rect;

/*
 * Pixel operations for <feDiffuseLighting> and <feSpecularLighting>. Not part of upstream AndroidSVG.
 *
 * The alpha channel of the input is the height of a surface, which is lit by a single light source.
 * All lengths and positions are in pixels.
 */
final class LightingEffect
{
   enum LightType { DISTANT, POINT, SPOT }

   // Width of the transition at the edge of a spotlight's cone, as a difference between cosines
   private static final float  CONE_EDGE = 0.016f;

   boolean  isSpecular;
   float    surfaceDepth;   // Height of an opaque pixel
   float    constant;
   float    exponent;

   LightType  lightType;
   float      lightX, lightY, lightZ;   // Position of point lights and spotlights
   float      spotExponent;
   float      spotCosCutoff;

   // Unit vector. Towards the light for distant lights, away from it for spotlights.
   private float  directionX, directionY, directionZ;


   void  setDirection(float x, float y, float z)
   {
      float  length = (float) Math.sqrt(x*x + y*y + z*z);
      if (length > 0f) {
         directionX = x / length;
         directionY = y / length;
         directionZ = z / length;
      }
   }


   /*
    * Pixels outside the given area are not taken into account, and are transparent in the result.
    */
   int[]  render(int[] src, int width, Rect area, int color, boolean linearRGB)
   {
      FilterEffects.ColorSpace  cs = FilterEffects.ColorSpace.of(linearRGB);
      float  red = cs.decode[(color >> 16) & 0xff] * constant;
      float  green = cs.decode[(color >> 8) & 0xff] * constant;
      float  blue = cs.decode[color & 0xff] * constant;

      int[]  dst = new int[src.length];
      for (int y = area.top; y < area.bottom; y++)
      {
         int  row = y * width;
         int  above = Math.max(y - 1, area.top) * width;
         int  below = Math.min(y + 1, area.bottom - 1) * width;
         for (int x = area.left; x < area.right; x++)
         {
            int  left = Math.max(x - 1, area.left);
            int  right = Math.min(x + 1, area.right - 1);

            // The surface normal, from a Sobel filter
            float  topLeft = alpha(src, above + left);
            float  topRight = alpha(src, above + right);
            float  bottomLeft = alpha(src, below + left);
            float  bottomRight = alpha(src, below + right);
            float  nx = -surfaceDepth / 4 * (topRight + 2 * alpha(src, row + right) + bottomRight
                                             - topLeft - 2 * alpha(src, row + left) - bottomLeft);
            float  ny = -surfaceDepth / 4 * (bottomLeft + 2 * alpha(src, below + x) + bottomRight
                                             - topLeft - 2 * alpha(src, above + x) - topRight);
            float  normalLength = (float) Math.sqrt(nx*nx + ny*ny + 1);

            // Unit vector from the surface to the light
            float  lx = directionX;
            float  ly = directionY;
            float  lz = directionZ;
            if (lightType != LightType.DISTANT) {
               lx = lightX - (x + 0.5f);
               ly = lightY - (y + 0.5f);
               lz = lightZ - surfaceDepth * alpha(src, row + x);
               float  length = (float) Math.sqrt(lx*lx + ly*ly + lz*lz);
               if (length > 0f) {
                  lx /= length;
                  ly /= length;
                  lz /= length;
               }
            }

            float  intensity;
            if (isSpecular) {
               // The eye is infinitely far away, so the halfway vector is L + (0,0,1)
               float  length = (float) Math.sqrt(lx*lx + ly*ly + (lz + 1) * (lz + 1));
               float  cos = (length > 0f) ? (nx*lx + ny*ly + lz + 1) / (normalLength * length) : 0f;
               intensity = (cos > 0f) ? (float) Math.pow(cos, exponent) : 0f;
            } else {
               intensity = Math.max(0f, (nx*lx + ny*ly + lz) / normalLength);
            }
            if (lightType == LightType.SPOT)
               intensity *= spotIntensity(-(lx*directionX + ly*directionY + lz*directionZ));

            float  r = Math.min(1f, red * intensity);
            float  g = Math.min(1f, green * intensity);
            float  b = Math.min(1f, blue * intensity);
            dst[row + x] = isSpecular ? FilterEffects.fromPremultiplied(Math.max(r, Math.max(g, b)), r, g, b, cs)
                                      : FilterEffects.fromPremultiplied(1f, r, g, b, cs);
         }
      }
      return dst;
   }


   private float  spotIntensity(float cos)
   {
      if (cos <= 0f || cos < spotCosCutoff)
         return 0f;
      return (float) Math.pow(cos, spotExponent) * Math.min(1f, (cos - spotCosCutoff) / CONE_EDGE);
   }


   private static float  alpha(int[] src, int index)
   {
      return (src[index] >>> 24) / 255f;
   }
}
