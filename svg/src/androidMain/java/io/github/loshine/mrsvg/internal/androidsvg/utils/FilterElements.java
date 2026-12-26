package io.github.loshine.mrsvg.internal.androidsvg.utils;

import android.graphics.Rect;

import org.xml.sax.Attributes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio;
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.NotDirectlyRendered;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgContainer;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase;
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgObject;

/*
 * The <filter> element and its descendants. Not part of upstream AndroidSVG.
 *
 * Each filter primitive knows how to parse its attributes and how to produce its result. The pixel
 * operations are in FilterEffects. SVGAndroidRenderer connects the primitives to each other.
 */
final class FilterElements
{
   private FilterElements() {}


   /*
    * Returns a new element for a tag that can appear inside a <filter>, or null if it isn't supported.
    */
   static FilterElement  create(String tag)
   {
      switch (tag)
      {
         case "feBlend":             return new FeBlend();
         case "feColorMatrix":       return new FeColorMatrix();
         case "feComponentTransfer": return new FeComponentTransfer();
         case "feComposite":         return new FeComposite();
         case "feDiffuseLighting":   return new FeLighting(tag, false);
         case "feDisplacementMap":   return new FeDisplacementMap();
         case "feDistantLight":      return new LightSource(tag, LightingEffect.LightType.DISTANT);
         case "feFlood":             return new FeFlood();
         case "feFuncR":             return new FeFunc(tag, 0);
         case "feFuncG":             return new FeFunc(tag, 1);
         case "feFuncB":             return new FeFunc(tag, 2);
         case "feFuncA":             return new FeFunc(tag, 3);
         case "feGaussianBlur":      return new FeGaussianBlur();
         case "feImage":             return new FeImage();
         case "feMerge":             return new FeMerge();
         case "feMergeNode":         return new FeMergeNode();
         case "feMorphology":        return new FeMorphology();
         case "feOffset":            return new FeOffset();
         case "fePointLight":        return new LightSource(tag, LightingEffect.LightType.POINT);
         case "feSpecularLighting":  return new FeLighting(tag, true);
         case "feSpotLight":         return new LightSource(tag, LightingEffect.LightType.SPOT);
         case "feTurbulence":        return new FeTurbulence();
         default:                    return null;
      }
   }


   //==============================================================================
   // Support classes


   // Typed access to the attributes of an element
   static class  FilterAttributes
   {
      private final Attributes  attributes;

      FilterAttributes(Attributes attributes)
      {
         this.attributes = attributes;
      }


      // Returns null if the attribute is missing
      String  string(String name)
      {
         for (int i=0; i<attributes.getLength(); i++) {
            if (name.equals(attributes.getLocalName(i)))
               return attributes.getValue(i).trim();
         }
         return null;
      }


      String  string(String name, String defaultValue)
      {
         String  val = string(name);
         return (val != null) ? val : defaultValue;
      }


      Length  length(String name) throws SVGParseException
      {
         String  val = string(name);
         return (val != null) ? SVGParserImpl.parseLength(val) : null;
      }


      float  number(String name, float defaultValue) throws SVGParseException
      {
         String  val = string(name);
         return (val != null) ? SVGParserImpl.parseFloat(val) : defaultValue;
      }


      // Returns an empty array if the attribute is missing
      float[]  numbers(String name) throws SVGParseException
      {
         TextScanner  scan = new TextScanner(string(name, ""));
         float[]      numbers = new float[0];
         scan.skipWhitespace();
         while (!scan.empty())
         {
            float  number = scan.nextFloat();
            if (Float.isNaN(number))
               throw new SVGParseException("Invalid number list in attribute " + name);
            numbers = Arrays.copyOf(numbers, numbers.length + 1);
            numbers[numbers.length - 1] = number;
            scan.skipCommaWhitespace();
         }
         return numbers;
      }


      // One or two numbers. The second defaults to the first.
      float[]  numberPair(String name) throws SVGParseException
      {
         float[]  numbers = numbers(name);
         switch (numbers.length)
         {
            case 0:  return new float[] {0f, 0f};
            case 1:  return new float[] {numbers[0], numbers[0]};
            case 2:  return numbers;
            default: throw new SVGParseException("Too many numbers in attribute " + name);
         }
      }
   }


   // Converts the values of primitive attributes to pixels
   static class  FilterUnits
   {
      final float  scaleX, scaleY;      // Pixels per user unit
      final float  originX, originY;    // Position of the first pixel, relative to the user space origin

      private final Box  box;   // Bounding box that values are relative to, or null if they are in user units

      FilterUnits(float scaleX, float scaleY, float originX, float originY, Box box)
      {
         this.scaleX = scaleX;
         this.scaleY = scaleY;
         this.originX = originX;
         this.originY = originY;
         this.box = box;
      }

      float  lengthX(float v)
      {
         return v * scaleX * (box != null ? box.width : 1f);
      }

      float  lengthY(float v)
      {
         return v * scaleY * (box != null ? box.height : 1f);
      }

      float  pointX(float v)
      {
         return lengthX(v) + (box != null ? box.minX * scaleX : 0f) - originX;
      }

      float  pointY(float v)
      {
         return lengthY(v) + (box != null ? box.minY * scaleY : 0f) - originY;
      }

      // For lengths that are perpendicular to the image
      float  pointZ(float v)
      {
         float  boxSize = (box != null) ? (float) Math.sqrt((box.width * box.width + box.height * box.height) / 2) : 1f;
         return depth(v) * boxSize;
      }

      float  depth(float v)
      {
         return v * (scaleX + scaleY) / 2;
      }
   }


   // What a primitive needs to know in order to produce its result
   static class  FilterContext
   {
      final SVGAndroidRenderer  renderer;
      final int                 width, height;
      final FilterUnits         units;
      final Box                 subregion;         // Of the primitive, in user space
      final Rect                subregionPixels;   // As above, but limited to the size of the image
      final Style               style;
      final boolean             linearRGB;

      FilterContext(SVGAndroidRenderer renderer, int width, int height, FilterUnits units, Box subregion, Rect subregionPixels, Style style)
      {
         this.renderer = renderer;
         this.width = width;
         this.height = height;
         this.units = units;
         this.subregion = subregion;
         this.subregionPixels = subregionPixels;
         this.style = style;
         this.linearRGB = (style.colorInterpolationFilters == Style.ColorInterpolation.linearRGB);
      }
   }


   //==============================================================================
   // Base classes


   static abstract class  FilterElement extends SvgElementBase implements SvgContainer
   {
      abstract void  parse(FilterAttributes attributes) throws SVGParseException;

      // Most filter elements have no child elements of interest
      @Override
      public List<SvgObject>  getChildren() { return Collections.emptyList(); }
      @Override
      public void  addChild(SvgObject elem) { /* do nothing */ }
   }


   // An element that defines the area a filter, or one of its primitives, applies to
   static abstract class  FilterArea extends FilterElement
   {
      Length  x;
      Length  y;
      Length  width;
      Length  height;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         x = attributes.length("x");
         y = attributes.length("y");
         width = attributes.length("width");
         height = attributes.length("height");
      }
   }


   static abstract class  FilterPrimitive extends FilterArea
   {
      String  in;
      String  result;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         in = attributes.string("in");
         result = attributes.string("result");
      }

      // The names of the inputs. Null stands for the result of the previous primitive.
      String[]  getInputs() { return new String[] {in}; }

      // How far away, in pixels, an input pixel can be from the result pixels it affects
      float  reachX(FilterUnits units) { return 0f; }
      float  reachY(FilterUnits units) { return 0f; }

      // Returns the resulting image, before it is cropped to the subregion. Must not modify the inputs.
      abstract int[]  render(FilterContext context, int[][] inputs);
   }


   //==============================================================================
   // Elements


   static class  Filter extends FilterArea implements NotDirectlyRendered
   {
      // Inputs that aren't the result of a primitive
      static final int  SOURCE_GRAPHIC = -1;   // Also the predecessor of the first primitive
      static final int  SOURCE_ALPHA   = -2;
      static final int  FILL_PAINT     = -3;
      static final int  STROKE_PAINT   = -4;

      final List<SvgObject>  primitives = new ArrayList<>();

      boolean  filterUnitsAreUser;
      boolean  primitiveUnitsAreUser;
      boolean  isUnsupported;  // Uses features we can't render. References to it are ignored.

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         filterUnitsAreUser = "userSpaceOnUse".equals(attributes.string("filterUnits"));
         primitiveUnitsAreUser = !"objectBoundingBox".equals(attributes.string("primitiveUnits"));
         // Inheriting from another filter was removed in SVG 2
         if (attributes.string("href") != null)
            throw new SVGParseException("href is not supported");
         super.parse(attributes);
      }

      @Override
      public List<SvgObject>  getChildren() { return primitives; }
      @Override
      public void  addChild(SvgObject elem)
      {
         if (elem instanceof FilterPrimitive)
            primitives.add(elem);
      }
      @Override
      String  getNodeName() { return "filter"; }

      FilterPrimitive  getPrimitive(int index)
      {
         return (FilterPrimitive) primitives.get(index);
      }


      /*
       * Returns the inputs of each primitive, either as the index of the primitive that produces it or
       * as one of the constants above.
       */
      int[][]  resolveInputs()
      {
         Map<String, Integer>  results = new HashMap<>();
         int[][]  inputs = new int[primitives.size()][];
         for (int i=0; i<inputs.length; i++)
         {
            FilterPrimitive  primitive = getPrimitive(i);
            String[]         names = primitive.getInputs();
            inputs[i] = new int[names.length];
            for (int j=0; j<names.length; j++)
               inputs[i][j] = resolveInput(names[j], i - 1, results);
            if (primitive.result != null)
               results.put(primitive.result, i);
         }
         return inputs;
      }


      private static int  resolveInput(String name, int previous, Map<String, Integer> results)
      {
         if (name == null)
            return previous;
         switch (name)
         {
            case "BackgroundImage":   // Not available. Substituting the element itself is what Skia does.
            case "BackgroundAlpha":
            case "SourceGraphic":
               return SOURCE_GRAPHIC;
            case "SourceAlpha":
               return SOURCE_ALPHA;
            case "FillPaint":
               return FILL_PAINT;
            case "StrokePaint":
               return STROKE_PAINT;
            default:
               Integer  index = results.get(name);
               return (index != null) ? index : previous;
         }
      }
   }


   static class  FeBlend extends FilterPrimitive
   {
      private String                  in2;
      private FilterEffects.Combiner  mode;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         in2 = attributes.string("in2");
         switch (attributes.string("mode", "normal"))
         {
            case "multiply": mode = FilterEffects.MULTIPLY; break;
            case "screen":   mode = FilterEffects.SCREEN; break;
            case "darken":   mode = FilterEffects.DARKEN; break;
            case "lighten":  mode = FilterEffects.LIGHTEN; break;
            default:         mode = FilterEffects.OVER; break;
         }
      }

      @Override
      String[]  getInputs() { return new String[] {in, in2}; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.combine(inputs[0], inputs[1], mode, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feBlend"; }
   }


   static class  FeColorMatrix extends FilterPrimitive
   {
      private float[]  matrix;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         float[]  values = attributes.numbers("values");

         // Missing values, or the wrong number of them, leave the image unchanged
         matrix = FilterEffects.identityMatrix();
         switch (attributes.string("type", "matrix"))
         {
            case "saturate":
               if (values.length == 1)
                  matrix = FilterEffects.saturateMatrix(values[0]);
               break;
            case "hueRotate":
               if (values.length == 1)
                  matrix = FilterEffects.hueRotateMatrix(values[0]);
               break;
            case "luminanceToAlpha":
               matrix = FilterEffects.luminanceToAlphaMatrix();
               break;
            default:
               if (values.length == matrix.length)
                  matrix = values;
               break;
         }
      }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.colorMatrix(inputs[0], matrix, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feColorMatrix"; }
   }


   static class  FeComponentTransfer extends FilterPrimitive
   {
      private final FeFunc[]  functions = new FeFunc[4];   // In the order R, G, B, A

      @Override
      public void  addChild(SvgObject elem)
      {
         if (elem instanceof FeFunc)
            functions[((FeFunc) elem).channel] = (FeFunc) elem;
      }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.componentTransfer(inputs[0], functions, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feComponentTransfer"; }
   }


   static class  FeFunc extends FilterElement implements FilterEffects.TransferFunction
   {
      final int  channel;

      private final String  tag;
      private String   type;
      private float[]  tableValues;
      private float    slope, intercept;
      private float    amplitude, exponent, offset;

      FeFunc(String tag, int channel)
      {
         this.tag = tag;
         this.channel = channel;
      }

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         type = attributes.string("type", "identity");
         tableValues = attributes.numbers("tableValues");
         slope = attributes.number("slope", 1f);
         intercept = attributes.number("intercept", 0f);
         amplitude = attributes.number("amplitude", 1f);
         exponent = attributes.number("exponent", 1f);
         offset = attributes.number("offset", 0f);
      }

      @Override
      public float  apply(float v)
      {
         int  n = tableValues.length;
         switch (type)
         {
            case "table":
               if (n == 0)
                  return v;
               int    k = Math.min((int) (v * (n - 1)), n - 1);
               float  next = tableValues[Math.min(k + 1, n - 1)];
               return tableValues[k] + (v * (n - 1) - k) * (next - tableValues[k]);
            case "discrete":
               return (n == 0) ? v : tableValues[Math.min((int) (v * n), n - 1)];
            case "linear":
               return slope * v + intercept;
            case "gamma":
               return amplitude * (float) Math.pow(v, exponent) + offset;
            default:
               return v;
         }
      }

      @Override
      String  getNodeName() { return tag; }
   }


   static class  FeComposite extends FilterPrimitive
   {
      private String                  in2;
      private FilterEffects.Combiner  operator;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         in2 = attributes.string("in2");
         switch (attributes.string("operator", "over"))
         {
            case "in":    operator = FilterEffects.IN; break;
            case "out":   operator = FilterEffects.OUT; break;
            case "atop":  operator = FilterEffects.ATOP; break;
            case "xor":   operator = FilterEffects.XOR; break;
            case "arithmetic":
               operator = FilterEffects.arithmetic(attributes.number("k1", 0f), attributes.number("k2", 0f),
                                                   attributes.number("k3", 0f), attributes.number("k4", 0f));
               break;
            default:      operator = FilterEffects.OVER; break;
         }
      }

      @Override
      String[]  getInputs() { return new String[] {in, in2}; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.combine(inputs[0], inputs[1], operator, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feComposite"; }
   }


   static class  FeDisplacementMap extends FilterPrimitive
   {
      private String  in2;
      private float   scale;
      private int     channelX, channelY;   // Position of the channel within an ARGB value

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         in2 = attributes.string("in2");
         scale = attributes.number("scale", 0f);
         channelX = parseChannel(attributes.string("xChannelSelector", "A"));
         channelY = parseChannel(attributes.string("yChannelSelector", "A"));
      }

      private static int  parseChannel(String val)
      {
         switch (val)
         {
            case "R": return 16;
            case "G": return 8;
            case "B": return 0;
            default:  return 24;
         }
      }

      @Override
      String[]  getInputs() { return new String[] {in, in2}; }

      @Override
      float  reachX(FilterUnits units) { return Math.abs(units.lengthX(scale)) / 2; }
      @Override
      float  reachY(FilterUnits units) { return Math.abs(units.lengthY(scale)) / 2; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.displace(inputs[0], inputs[1], context.width, context.height,
                                       context.units.lengthX(scale), context.units.lengthY(scale),
                                       channelX, channelY, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feDisplacementMap"; }
   }


   static class  FeFlood extends FilterPrimitive
   {
      @Override
      String[]  getInputs() { return new String[0]; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         Style  style = context.style;
         int    color = SVGAndroidRenderer.colourWithOpacity(style.resolveColor(style.floodColor), style.floodOpacity);
         int[]  image = new int[context.width * context.height];
         Arrays.fill(image, color);
         return image;
      }

      @Override
      String  getNodeName() { return "feFlood"; }
   }


   static class  FeGaussianBlur extends FilterPrimitive
   {
      private float  deviationX;
      private float  deviationY;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         float[]  deviation = attributes.numberPair("stdDeviation");
         // A negative value disables the effect
         if (deviation[0] >= 0f && deviation[1] >= 0f) {
            deviationX = deviation[0];
            deviationY = deviation[1];
         }
      }

      @Override
      float  reachX(FilterUnits units) { return 3 * units.lengthX(deviationX); }
      @Override
      float  reachY(FilterUnits units) { return 3 * units.lengthY(deviationY); }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.gaussianBlur(inputs[0], context.width, context.height,
                                           context.units.lengthX(deviationX), context.units.lengthY(deviationY),
                                           context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feGaussianBlur"; }
   }


   static class  FeImage extends FilterPrimitive
   {
      private String               href;
      private PreserveAspectRatio  preserveAspectRatio;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         href = attributes.string("href", "");
         if (href.startsWith("#"))
            throw new SVGParseException("references to elements are not supported");
         String  positioning = attributes.string("preserveAspectRatio");
         preserveAspectRatio = (positioning != null) ? PreserveAspectRatio.of(positioning) : PreserveAspectRatio.LETTERBOX;
      }

      @Override
      String[]  getInputs() { return new String[0]; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return context.renderer.renderFilterImage(context, href, preserveAspectRatio);
      }

      @Override
      String  getNodeName() { return "feImage"; }
   }


   // Both <feDiffuseLighting> and <feSpecularLighting>
   static class  FeLighting extends FilterPrimitive
   {
      private final String   tag;
      private final boolean  isSpecular;

      private float  surfaceScale;
      private float  constant;
      private float  exponent;

      private LightSource  light;

      FeLighting(String tag, boolean isSpecular)
      {
         this.tag = tag;
         this.isSpecular = isSpecular;
      }

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         surfaceScale = attributes.number("surfaceScale", 1f);
         constant = attributes.number(isSpecular ? "specularConstant" : "diffuseConstant", 1f);
         exponent = attributes.number("specularExponent", 1f);
         if (constant < 0f)
            throw new SVGParseException("Lighting constants cannot be negative");
      }

      @Override
      public void  addChild(SvgObject elem)
      {
         if (elem instanceof LightSource && light == null)
            light = (LightSource) elem;
      }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         if (light == null)
            return new int[inputs[0].length];   // "If no light source is specified, the result is transparent black"

         LightingEffect  effect = new LightingEffect();
         effect.isSpecular = isSpecular;
         effect.surfaceDepth = context.units.depth(surfaceScale);
         effect.constant = constant;
         effect.exponent = exponent;
         light.configure(effect, context.units);
         return effect.render(inputs[0], context.width, context.subregionPixels,
                              context.style.resolveColor(context.style.lightingColor), context.linearRGB);
      }

      @Override
      String  getNodeName() { return tag; }
   }


   static class  LightSource extends FilterElement
   {
      private final String                    tag;
      private final LightingEffect.LightType  type;

      private float  azimuth, elevation;                 // Distant lights
      private float  x, y, z;                            // Point lights and spotlights
      private float  pointsAtX, pointsAtY, pointsAtZ;    // Spotlights
      private float  exponent;
      private float  coneAngle;

      LightSource(String tag, LightingEffect.LightType type)
      {
         this.tag = tag;
         this.type = type;
      }

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         azimuth = attributes.number("azimuth", 0f);
         elevation = attributes.number("elevation", 0f);
         x = attributes.number("x", 0f);
         y = attributes.number("y", 0f);
         z = attributes.number("z", 0f);
         pointsAtX = attributes.number("pointsAtX", 0f);
         pointsAtY = attributes.number("pointsAtY", 0f);
         pointsAtZ = attributes.number("pointsAtZ", 0f);
         exponent = attributes.number("specularExponent", 1f);
         coneAngle = Math.min(180f, Math.abs(attributes.number("limitingConeAngle", 180f)));
      }

      void  configure(LightingEffect effect, FilterUnits units)
      {
         effect.lightType = type;
         if (type == LightingEffect.LightType.DISTANT) {
            double  a = Math.toRadians(azimuth);
            double  e = Math.toRadians(elevation);
            effect.setDirection((float) (Math.cos(a) * Math.cos(e)) * units.scaleX,
                                (float) (Math.sin(a) * Math.cos(e)) * units.scaleY,
                                units.depth((float) Math.sin(e)));
            return;
         }
         effect.lightX = units.pointX(x);
         effect.lightY = units.pointY(y);
         effect.lightZ = units.pointZ(z);
         effect.setDirection(units.pointX(pointsAtX) - effect.lightX,
                             units.pointY(pointsAtY) - effect.lightY,
                             units.pointZ(pointsAtZ) - effect.lightZ);
         effect.spotExponent = exponent;
         effect.spotCosCutoff = (float) Math.cos(Math.toRadians(coneAngle));
      }

      @Override
      String  getNodeName() { return tag; }
   }


   static class  FeMerge extends FilterPrimitive
   {
      private final List<String>  inputs = new ArrayList<>();

      @Override
      public void  addChild(SvgObject elem)
      {
         if (elem instanceof FeMergeNode)
            inputs.add(((FeMergeNode) elem).in);
      }

      @Override
      String[]  getInputs() { return inputs.toArray(new String[0]); }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         if (inputs.length == 0)
            return new int[context.width * context.height];
         int[]  image = inputs[0];
         for (int i=1; i<inputs.length; i++)
            image = FilterEffects.combine(inputs[i], image, FilterEffects.OVER, context.linearRGB);
         return image;
      }

      @Override
      String  getNodeName() { return "feMerge"; }
   }


   static class  FeMergeNode extends FilterElement
   {
      String  in;

      @Override
      void  parse(FilterAttributes attributes)
      {
         in = attributes.string("in");
      }

      @Override
      String  getNodeName() { return "feMergeNode"; }
   }


   static class  FeMorphology extends FilterPrimitive
   {
      private boolean  isDilate;
      private float    radiusX, radiusY;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         isDilate = "dilate".equals(attributes.string("operator"));
         float[]  radius = attributes.numberPair("radius");
         // A negative value disables the effect
         if (radius[0] >= 0f && radius[1] >= 0f) {
            radiusX = radius[0];
            radiusY = radius[1];
         }
      }

      @Override
      float  reachX(FilterUnits units) { return units.lengthX(radiusX); }
      @Override
      float  reachY(FilterUnits units) { return units.lengthY(radiusY); }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.morphology(inputs[0], context.width, context.height, isDilate,
                                         Math.round(context.units.lengthX(radiusX)), Math.round(context.units.lengthY(radiusY)),
                                         context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feMorphology"; }
   }


   static class  FeOffset extends FilterPrimitive
   {
      private float  dx, dy;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         dx = attributes.number("dx", 0f);
         dy = attributes.number("dy", 0f);
      }

      @Override
      float  reachX(FilterUnits units) { return Math.abs(units.lengthX(dx)); }
      @Override
      float  reachY(FilterUnits units) { return Math.abs(units.lengthY(dy)); }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         return FilterEffects.offset(inputs[0], context.width, context.height,
                                     Math.round(context.units.lengthX(dx)), Math.round(context.units.lengthY(dy)));
      }

      @Override
      String  getNodeName() { return "feOffset"; }
   }


   static class  FeTurbulence extends FilterPrimitive
   {
      private static final int  MAX_OCTAVES = 255;

      private float[]  baseFrequency;
      private int      octaves;
      private float    seed;
      private boolean  isFractalNoise;

      @Override
      void  parse(FilterAttributes attributes) throws SVGParseException
      {
         super.parse(attributes);
         baseFrequency = attributes.numberPair("baseFrequency");
         octaves = Math.max(0, Math.min(MAX_OCTAVES, (int) attributes.number("numOctaves", 1f)));
         seed = attributes.number("seed", 0f);
         isFractalNoise = "fractalNoise".equals(attributes.string("type"));
         if (baseFrequency[0] < 0f || baseFrequency[1] < 0f)
            throw new SVGParseException("baseFrequency cannot be negative");
      }

      @Override
      String[]  getInputs() { return new String[0]; }

      @Override
      int[]  render(FilterContext context, int[][] inputs)
      {
         TurbulenceEffect  effect = new TurbulenceEffect((int) seed, baseFrequency[0], baseFrequency[1], octaves, isFractalNoise);
         return effect.render(context.width, context.height, context.subregionPixels, context.units, context.linearRGB);
      }

      @Override
      String  getNodeName() { return "feTurbulence"; }
   }
}
