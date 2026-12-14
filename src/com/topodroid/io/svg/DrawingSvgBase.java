/* @file DrawingSvgBase.java
 *
 * @author marco corvi
 * @date oct 2019
 *
 * @brief TopoDroid drawing: svg export base class
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.io.svg;

import com.topodroid.TDX.DrawingUtil;
import com.topodroid.TDX.IDrawingLink;
import com.topodroid.util.TDMath;
import com.topodroid.util.TDLog;
import com.topodroid.util.TDFile;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.math.Point2D;
import com.topodroid.prefs.TDSetting;

import com.topodroid.TDX.TDPath;
import com.topodroid.TDX.DrawingStationUser;
import com.topodroid.TDX.DrawingStationName;
import com.topodroid.TDX.DrawingPointPath;
import com.topodroid.TDX.DrawingPointLinePath;
import com.topodroid.TDX.DrawingLinePath;
import com.topodroid.TDX.DrawingAreaPath;
import com.topodroid.TDX.DrawingLabelPath;
import com.topodroid.TDX.DrawingPath;
import com.topodroid.TDX.DrawingAudioPath;
import com.topodroid.TDX.DrawingPhotoPath;
import com.topodroid.TDX.DrawingSpecialPath;
import com.topodroid.TDX.DrawingIO;
import com.topodroid.TDX.DrawingCommandManager;
import com.topodroid.TDX.LinePoint;
import com.topodroid.TDX.BrushManager;
import com.topodroid.TDX.SymbolPoint;
import com.topodroid.TDX.SymbolLine;
import com.topodroid.TDX.SymbolArea;
import com.topodroid.TDX.SymbolLibrary;
import com.topodroid.TDX.TDInstance;
import com.topodroid.TDX.ICanvasCommand;
import com.topodroid.TDX.TDExporter;

import java.util.Collections;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
// import java.util.HashMap;

// import java.io.FileWriter;
import java.io.StringWriter;
import java.io.PrintWriter;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Set;

/* Inkscape units
 * - The root element can have width and height with units, which with the proper view-box
 *   determines the scale for the drawing (real-world value of the SVG user units)
 * - User-unit: unit length in the current user coord system
 * - Unit-id: can be mm, cm, in, pt, px, pc ...
 * - Scale-factor: (from SVG root width/height and view-box) maps user-units in the doc to real-world units
 *
 * Example <svg width="100cm" height="60cm" viewBox="0 0, 50 30">
 *   ViewPort: the nominal size of the drawing is the viewport, 100x60 cm
 *   ViewBox: the rectangle in user-space that covers the viewport.
 *   (0,0) upper-left corner, (50,30) lower-right corner.
 *
 *   If the unit-id is missing the user-unit is intended:
 *   the drawing is 50x30 user-units ( 1 user-unit = 2 cm )
 *     width="10"  -> 10 user-units = 2 in (at nominal drawing size)
 *     width="1in" -> 96 user-units = 19.2 in
 *   the user-unit can be scaled by a transform="scale(0.75,0.75)" -> user-unit is scaled to 3/4
 *   
 * The scale factor is 0.2 in/user-unit ( therefore 10 user-unit = 2 in, above ) 
 * Initial user-unit is 96 px / in
 * has a CSS value of 96 pxl / inch ( 1 in = 25.4 mm )
 *
 */
public class DrawingSvgBase
{
  // FIXME station scale is 0.3
  // FIXME_SYMBOL
  static final protected float POINT_SCALE  = 2.5f; // was 10
  static final protected float LABEL_SCALE  = 0.5f; // was POINT_SCALE/10
  static final protected float POINT_RADIUS = 10.0f;
  static final protected float RADIUS = 3.0f;
  // float SCALE_FIX = util.SCALE_FIX; // 20.0f

  protected static final String end_grp = "</g>\n";
  protected static final String end_svg = "</svg>\n";

  protected static final String group_mode_open  = " inkscape:groupmode=\"layer\" >\n"; // issue 173 drop i:layer=\"yes\"
  protected static final String group_mode_close = " inkscape:groupmode=\"layer\" />\n"; // issue 173 drop i:layer=\"yes\"

  private final static String ALL = "all";
  
  protected class XSection
  {
    String mFilename;
    float  mX, mY;

    XSection( String filename, float x, float y ) 
    {
      mFilename = filename;
      mX = x; 
      mY = y;
    }
  }

  /** print a point X-Y
   * @param pw   writer
   * @param prefix   string prefix
   * @param x        X coord
   * @param y        Y coord
   */
  static protected void printPoint( PrintWriter pw, String prefix, float x, float y )
  {
    pw.format(Locale.US, "%s %.2f %.2f", prefix, x*TDSetting.mToSvg, y*TDSetting.mToSvg );
  }

  /** print a point X-Y with x, y attribute tags
   * @param pw   writer
   * @param prefix   string prefix
   * @param x        X coord
   * @param y        Y coord
   */
  static protected void printPointWithXY( PrintWriter pw, String prefix, float x, float y )
  {
    pw.format(Locale.US, "%s x=\"%.2f\" y=\"%.2f\" ", prefix, x*TDSetting.mToSvg, y*TDSetting.mToSvg );
  }

  /** print a point X-Y with cx, cy attribute tags
   * @param pw   writer
   * @param prefix   string prefix
   * @param x        X coord
   * @param y        Y coord
   */
  static protected void printPointWithCXCY( PrintWriter pw, String prefix, float x, float y )
  {
    pw.format(Locale.US, "%s cx=\"%.2f\" cy=\"%.2f\" ", prefix, x*TDSetting.mToSvg, y*TDSetting.mToSvg );
  }

  static protected void printMarkerWithXY( PrintWriter pw, String marker, float x, float y, String css )
  {
    x *= TDSetting.mToSvg;
    y *= TDSetting.mToSvg;
    pw.format(Locale.US, "<path d=\"M %.2f %.2f L %.2f %.2f\" marker-start=\"url(#%s)\" class=\"%s\" />\n", x, y, x, y+0.01f, marker, css );
  } 

  /** print a segment with the closing angle-bracket
   * @param pw   writer
   * @param x1    X coord of the first point
   * @param y1    Y coord of the first point
   * @param x2    X coord of the second point
   * @param y2    Y coord of the second point
   */
  static protected void printSegmentWithClose( PrintWriter pw, float x1, float y1, float x2, float y2 )
  {
    pw.format(Locale.US, "M %.2f %.2f L %.2f %.2f\" />",
      x1*TDSetting.mToSvg, y1*TDSetting.mToSvg, x2*TDSetting.mToSvg, y2*TDSetting.mToSvg );
  }

  /** print a transform matrix
   * @param pw   writer
   * @param c    cosine
   * @param s    sine
   * @param x    x translate
   * @param y    y translate
   */
  static protected void printMatrix( PrintWriter pw, float c, float s, float x, float y )
  {
    pw.format(Locale.US, " transform=\"matrix(%.2f,%.2f,%.2f,%.2f,%.2f,%.2f)\"", c, s, -s, c, x*TDSetting.mToSvg, y*TDSetting.mToSvg );
  }

  /** @return the string hex RGB-color, with leading '#', of a path
   * @param path   path
   */
  static protected String pathToColor( DrawingPath path ) { return pathToColor( path.color() ); }

  /** @return the string hex RGB-color, with leading '#', of a color
   * @param color  color (integer)
   */
  static protected String pathToColor( int color )
  {
    int red = ( color >> 16 ) & 0xff; 
    int grn = ( color >>  8 ) & 0xff;
    int blu = ( color       ) & 0xff;
    if ( red > 0xcc ) red = 0xcc; // 2026-09 white cut-off
    if ( grn > 0xcc ) grn = 0xcc;
    if ( blu > 0xcc ) blu = 0xcc;
    // if ( red > 0xcc && grn > 0xcc && blu > 0xcc ) return "#cccccc"; // cut-off white
    return String.format( "#%02x%02x%02x", red, grn, blu );
  }

  protected ArrayList< XSection > getXSections( DrawingCommandManager plot, float xoff, float yoff )
  {
    ArrayList< XSection > xsections = new ArrayList<>();
    if ( TDSetting.mAutoXSections ) {
      for ( ICanvasCommand cmd : plot.getCommands() ) {
        if ( cmd.commandType() != 0 ) continue;
        DrawingPath path = (DrawingPath)cmd;
        if ( path.mType == DrawingPath.DRAWING_PATH_POINT ) {
          DrawingPointPath point = (DrawingPointPath)path;
          if ( BrushManager.isPointSection( point.mPointType ) ) {
            float xx = xoff+point.cx;
            float yy = yoff+point.cy;
            String scrapname = TDUtil.replacePrefix( TDInstance.survey, point.getOption(TDString.OPTION_SCRAP) );
            if ( scrapname != null ) {
              String scrapfile = scrapname + ".tdr";
              xsections.add( new XSection( scrapfile, xx, yy ) );
            }
          }
        }
      }
    }
    return xsections;
  }

  /** print out the lines of a grid
   * @param out     output writer
   * @param grid    grid lines
   * @param id      grid ID / CSS class
   * @param color   lines color string (hex withhout leading '#')
   * @param opacity lines opacity
   * @param xoff    X offset
   * @param yoff    Y offset
   * @param xmin    bounding box start X 
   * @param xmax    bounding box end X
   * @param ymin    bounding box start Y
   * @param ymax    bounding box end Y
   */
  static protected void printSvgGrid( BufferedWriter out, List< DrawingPath > grid, String id, String color, float opacity, 
                                      float xoff, float yoff, float xmin, float xmax, float ymin, float ymax )
  {
    if ( grid != null && grid.size() > 0 ) {
      StringWriter sw = new StringWriter();
      PrintWriter pw  = new PrintWriter(sw);
      pw.format(Locale.US, "<g id=\"%s\"\n", id );
      // if ( TDSetting.mCanClass ) { // FIXME_CLASS
        pw.format(Locale.US, " class=\"%s\" >\n", id );
      // } else {
      //   pw.format(Locale.US, " style=\"fill:none;stroke-opacity:%.1f;stroke-width=%.2f;stroke:#%s\" >\n", opacity, TDSetting.mSvgGridStroke, color );
      // }
      for ( DrawingPath p : grid ) {
        float x1 = xmin;
        float x2 = xmax;
        float y1 = ymin;
        float y2 = ymax;
        if ( p.x1 == p.x2 ) {
          if (p.x1 < xmin || p.x2 > xmax ) continue;
          x1 = x2 = p.x1;
        } else {
          if (p.y1 < ymin || p.y2 > ymax ) continue;
          y1 = y2 = p.y1;
        }
        // if ( TDSetting.mCanClass ) { // FIXME_CLASS
          // pw.format(Locale.US, "  <path class=\"%s\" d=\"", id ); 
          pw.format(Locale.US, "  <path d=\"" ); 
        // } else {
        //   pw.format(Locale.US, "  <path stroke-width=\"%.2f\" stroke=\"%s\" d=\"", TDSetting.mSvgGridStroke, color );
        // }
        printPoint( pw, "M",  xoff+x1, yoff+y1 );
        printPoint( pw, " L", xoff+x2, yoff+y2 );
        pw.format("\" />\n");
      }
      pw.format( end_grp );
      try {
        out.write( sw.getBuffer().toString() );
        out.flush();
      } catch ( IOException e ) {
        TDLog.e( "SVG grid i/o " + e.getMessage() );
      }
    }
  }

  /** export a line item to SVG
   * @param pw    output writer
   * @param line  line item
   * @param color color (hex with leading '#')
   * @param xoff  X offset
   * @param yoff  Y offset
   */
  static protected void toSvg( PrintWriter pw, DrawingLinePath line, String color, float xoff, float yoff ) 
  {
    String th_name = line.getFullThNameEscapedColon( ); 
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      pw.format(Locale.US, "<path class=\"l-%s\" fill=\"none\"", th_name );
    // } else {
    //   pw.format(Locale.US, "  <path stroke=\"%s\" stroke-width=\"%.2f\" fill=\"none\" class=\"l-%s\"", color, TDSetting.mSvgLineStroke, th_name );
    // }
    boolean effect = BrushManager.hasLineEffect( line.lineType() );
    boolean arrow = th_name.equals( SymbolLibrary.GRADIENT ) || th_name.equals( SymbolLibrary.ARROW );
    if ( arrow && TDSetting.mSvgProgram != TDSetting.SVG_ADOBE ) {
      pw.format(" marker-end=\"url(#Triangle)\"");
    }
    else if ( th_name.equals( SymbolLibrary.SECTION ) )         pw.format(" stroke-dasharray=\"5 3\"");
    else if ( th_name.equals( SymbolLibrary.FAULT ) )           pw.format(" stroke-dasharray=\"8 4\"");
    else if ( th_name.equals( SymbolLibrary.FLOOR_MEANDER ) )   pw.format(" stroke-dasharray=\"6 2\"");
    else if ( th_name.equals( SymbolLibrary.CEILING_MEANDER ) ) pw.format(" stroke-dasharray=\"6 2\"");
    toSvgPointLine( pw, line, xoff, yoff, line.isClosed(), line.isReverse(), arrow, effect, line.isReversed() );
    pw.format(" />\n");
  }

  /** export an area item to SVG
   * @param pw    output writer
   * @param area  area item
   * @param color fill color (hex with leading '#')
   * @param xoff  X offset
   * @param yoff  Y offset
   */
  static protected void toSvg( PrintWriter pw, DrawingAreaPath area, String color, float xoff, float yoff )
  {
    String th_name = area.getFullThNameEscapedColon( ); 
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      pw.format(Locale.US, "<path class=\"a-%s\"", th_name );
    // } else {
    //   pw.format(Locale.US, "  <path stroke=\"black\" stroke-width=\"%.2f\" fill=\"%s\" fill-opacity=\"0.5\" class=\"a-%s\" ", TDSetting.mSvgLineStroke, color, th_name );
    // }
    toSvgPointLine( pw, area, xoff, yoff, true, false, false, false, false ); // area borders are closed, not reverse, not arrow, no effect
    pw.format(" />\n");
  }

  static protected void toSvg( PrintWriter pw, DrawingStationName st, float xoff, float yoff )
  {
    // // pw.format("<text font-size=\"20\" font-family=\"sans-serif\" fill=\"violet\" stroke=\"none\" text-anchor=\"middle\"");
    // pw.format("<text font-size=\"%d\" fill=\"violet\" stroke=\"none\" text-anchor=\"middle\" name=\"%s\"", TDSetting.mSvgStationSize, st.getName() );
    // printPointWithXY( pw, "", xoff+st.cx, yoff+st.cy );
    // pw.format(">%s</text>\n", st.getName() );
    toSvgName( pw, st.getName(), "violet", xoff + st.cx, yoff + st.cy);
  }

  static protected void toSvg( PrintWriter pw, DrawingStationUser sp, float xoff, float yoff )
  {
    // // pw.format("<text font-size=\"20\" font-family=\"sans-serif\" fill=\"black\" stroke=\"none\" text-anchor=\"middle\"");
    // pw.format("<text font-size=\"%d\" fill=\"black\" stroke=\"none\" text-anchor=\"middle\" name=\"point-%s\"", TDSetting.mSvgStationSize, sp.name() );
    // printPointWithXY( pw, "", xoff+sp.cx, yoff+sp.cy );
    // pw.format(">%s</text>\n", sp.name() );
    toSvgName( pw, sp.name(), "black", xoff+sp.cx, yoff+sp.cy);
  }

  /** print out a name
   * @param pw      writer
   * @param name    name
   * @param color   fill color name, eg "violet" (used: "violet", "black")
   * @param x       X position
   * @param y       Y position
   */
  static private void toSvgName( PrintWriter pw, String name, String color, float x, float y )
  {
    name = TDExporter.toXml( name ); // (a. pologea)
    pw.format("<g id=\"station-%s\">\n", name);
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      pw.format("<text class=\"stations\" fill=\"%s\" stroke=\"%s\" id=\"s-%s\"", color, color, name ); // was without stroke
    // } else {
    //   pw.format("<text font-size=\"%d\" fill=\"%s\" stroke=\"%s\" text-anchor=\"middle\" id=\"s-%s\"", TDSetting.mSvgStationSize, color, color, name ); // was stroke=\"none\"
    // }
    printPointWithXY( pw, "", x, y + (POINT_RADIUS * 1.5f) );
    pw.format(">%s</text>\n", name );
    printMarkerWithXY( pw, "Station", x, y, "triangle" );
    // printPointWithCXCY( pw, "<circle", x, y );
    // pw.format(Locale.US, " r=\"%.2f\" ", (float)(POINT_RADIUS / 5) );
    // // if ( TDSetting.mCanClass ) { // FIXME_CLASS
    //   pw.format(Locale.US, " class=\"circle-point\" />\n" );
    // // } else {
    // //   pw.format(Locale.US, " style=\"fill:none;stroke:black;stroke-width:%.2f\" />\n", TDSetting.mSvgPointStroke );
    // // }
    pw.write( end_grp ); // station-
  }

  /**
   * @param closed  whether the line path is closed
   * @param reverse whether the line type is reverse
   * @param arrow   whether the line path has a arrow tip
   */
  static private void toSvgPointLine( PrintWriter pw, DrawingPointLinePath lp, float xoff, float yoff,
                                      boolean closed, boolean reverse, boolean arrow, boolean effect, boolean is_reversed )
  {
    float bezier_step = TDSetting.getBezierStep();
    pw.format(" d=\"");
    LinePoint p = lp.first();
    float x0 = xoff+p.x;
    float y0 = yoff+p.y;
    printPoint( pw, "M", xoff+p.x, yoff+p.y );
    for ( p = p.mNext; p != null; p = p.mNext ) { 
      float x3 = xoff+p.x;
      float y3 = yoff+p.y;
      if ( p.has_cp ) { // FIXME this converts the cubic with a thickly interpolated polyline
        float x1 = xoff + p.x1;
        float y1 = yoff + p.y1;
        float x2 = xoff + p.x2;
        float y2 = yoff + p.y2;
	float len = (x1-x0)*(x1-x0) + (x2-x1)*(x2-x1) + (x3-x2)*(x3-x2) + (x3-x0)*(x3-x0)
	          + (y1-y0)*(y1-y0) + (y2-y1)*(y2-y1) + (y3-y2)*(y3-y2) + (y3-y0)*(y3-y0);
	int np = (int)( TDMath.sqrt( len ) * bezier_step + 0.5f );
	if ( np > 1 ) {
	  com.topodroid.algo.bezier.BezierCurve bc = new com.topodroid.algo.bezier.BezierCurve( x0, y0, x1, y1, x2, y2, x3, y3 );
	  for ( int n=1; n < np; ++n ) {
	    Point2D pb = bc.evaluate( (float)n / (float)np );
            printPoint( pw, " L", pb.x, pb.y );
          }
	}
      } 
      printPoint( pw, " L", x3, y3 );
      x0 = x3;
      y0 = y3;
    }
    // p = lp.last();
    if ( closed ) { 
      pw.format(" Z ");
    } else {
      if ( arrow && TDSetting.mSvgProgram == TDSetting.SVG_ADOBE ) {
        LinePoint p0 = lp.first();
        LinePoint pp = p0.mNext;
        if ( ! reverse ) { // is line-type is not reversed use last and prev
          p0 = lp.last();
          pp = p0.mPrev;
        }
        float ca = p0.x - pp.x;
        float sa = p0.y - pp.y;
        float da = TDMath.sqrt( ca * ca + sa * sa );
        float ap = (ca + sa)*0.7071678117f * 10 / da; // 10 = 25 cm
        float am = (ca - sa)*0.7071678117f * 10 / da;
        Point2D p1 = new Point2D( p0.x - am, p0.y - ap );
        Point2D p2 = new Point2D( p0.x - ap, p0.y + am );
        printPoint( pw, " M", xoff + p1.x, yoff + p1.y );
        printPoint( pw, " L", xoff + p0.x, yoff + p0.y );
        printPoint( pw, " L", xoff + p2.x, yoff + p2.y );
      } else if ( effect && TDSetting.mSvgLineDirection ) {
        if ( TDSetting.mSvgProgram == TDSetting.SVG_ADOBE ) {
          LinePoint p1 = lp.middle();
          LinePoint p0 = p1.mPrev; if ( p0 == null ) p0 = p1;
          LinePoint p2 = p1.mNext; if ( p2 == null ) p2 = p1;
          if ( p0 != p2 ) {
            float ca = p2.x - p0.x;
            float sa = p2.y - p0.y;
            float da = TDMath.sqrt( ca * ca + sa * sa );
            ca /= da;
            sa /= da;
            Point2D pp;
            if ( is_reversed ) {
              pp = new Point2D( p1.x - sa * 15, p1.y + ca * 15 );
            } else {
              pp = new Point2D( p1.x + sa * 15, p1.y - ca * 15 );
            }
            printPoint( pw, " M", xoff + p1.x, yoff + p1.y );
            printPoint( pw, " L", xoff + pp.x, yoff + pp.y );
          }
        } else {
          if ( is_reversed ) {
            pw.format("\" marker-start=\"url(#rev)");
          } else {
            pw.format("\" marker-start=\"url(#dir)");
          }
        }
      }
    } 
    pw.format("\"");
  }

  /**
   * @param pw
   * @param point
   * @param color   color, hex with leading '#' (labels are black)
   * @param xoff
   * @param yoff 
   */
  static protected void toSvg( PrintWriter pw, DrawingPointPath point, String color, float xoff, float yoff )
  {
    int idx = point.mPointType;
    float scale = point.getScaleValue();
    String name = point.getFullThNameEscapedColon( );
    // TDLog.v( "SVG point " + name + " at " + point.cx + " " + point.cy );
    // if ( BrushManager.isPointReference( idx ) ) return; // TDSKETCH
    if ( point instanceof DrawingLabelPath /* name.equals( SymbolLibrary.LABEL ) */ ) {
      writeLabel( pw, (DrawingLabelPath)point, xoff, yoff );
      // String text = TDString.replaceNul( point.getPointText() );
      // if ( text == null ) return;
      // // pw.format("<!-- point %s -->\n", name );
      // float o = (float)(point.mOrientation);
      // float s = LABEL_SCALE * TDMath.sind( o ) * scale;
      // float c = LABEL_SCALE * TDMath.cosd( o ) * scale;
      // printPointWithXY( pw, "<text", 0, 0 );
      // pw.format(Locale.US, " font-size=\"%.2f\"", TDSetting.mSvgLabelSize * scale );
      // // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      //   pw.format( " class=\"p-label\"" );
      // // } else {
      // //   pw.format(Locale.US, " style=\"fill:black;stroke:black;stroke-width:%.2f\"", TDSetting.mSvgLabelStroke * scale );
      // // }
      // printMatrix( pw, c, s, (xoff+point.cx), (yoff+point.cy) );
      // pw.format( " >%s</text>\n", text );
    // } else if ( name.equals("continuation") ) {
    //   printPointWithXY( pw, "<text", xoff+point.cx, yoff+point.cy );
    //   pw.format(Locale.US, " style=\"fill:none;stroke:black;stroke-width:%.2f\">\?</text>\n", TDSetting.mSvgLabelStroke );
    // } else if ( name.equals("danger") ) {
    //   printPointWithXY( pw, "<text", xoff+point.cx, yoff+point.cy );
    //   pw.format(Locale.US, " style=\"fill:none;stroke:red;stroke-width:%.2f\">!</text>\n", TDSetting.mSvgLabelStroke );
    } else if ( BrushManager.isPointSection( idx ) ) {
      /* nothing */
    } else {
      pw.format("<!-- point %s -->\n", name );
      SymbolPoint sp = (SymbolPoint)BrushManager.getPointByIndex( idx );
      if ( sp != null ) {
        // if ( TDSetting.mCanClass ) { // FIXME_CLASS
          pw.format(Locale.US, "<g class=\"point\" style=\"stroke:%s\" >\n", color );
        // } else {
        //   pw.format(Locale.US, "<g style=\"fill:none;stroke:%s;stroke-width:%.2f\" >\n", color, TDSetting.mSvgPointStroke );
        // }
        // pw.format(Locale.US, "<g transform=\"translate(%.2f,%.2f), scale(%d), rotate(%.2f)\">\n", 
        //   (xoff+point.cx)*TDSetting.mToSvg, (yoff+point.cy)*TDSetting.mToSvg, POINT_SCALE, point.mOrientation );

        float o = (float)(point.mOrientation);
        pw.format(Locale.US, "<g" );
        printMatrix( pw, 1, 0, (xoff+point.cx), (yoff+point.cy) );
        pw.format(Locale.US, " >\n" );
        pw.format(Locale.US, "<use xlink:href=\"#%s\" x=\"-20\" y=\"-20\" width=\"40\" height=\"40\" ", name );
        pw.format(Locale.US, "transform=\"rotate(%.0f) scale(%.1f)\" />\n", o, POINT_SCALE+scale );
        pw.format( end_grp );
        pw.format( end_grp );
      } else {
        printPointWithCXCY( pw, "<circle", xoff+point.cx, yoff+point.cy );
        pw.format(Locale.US, " r=\"%.2f\" ", POINT_RADIUS * scale );
        // if ( TDSetting.mCanClass ) { // FIXME_CLASS
          pw.format(Locale.US, " class=\"circle-point\" />\n" );
        // } else {
        //   pw.format(Locale.US, " style=\"fill:none;stroke:black;stroke-width:%.2f\" />\n", TDSetting.mSvgPointStroke );
        // }
      }
    }
  }

  /** draw a xsection tdr
   * @param out         output writer
   * @param scrapfile   tdr file
   * @param dx          delta X applied when the trd items are read from the file
   * @param dy          delta Y
   * @param xoff        X offset applied when the items are drawn to the SVG output
   * @param yoff        Y offset
   */
  protected void writeXSectionToSvg(BufferedWriter out, String scrapfile, String scrapId, float dx, float dy, float xoff, float yoff )
  {
    ArrayList < DrawingPath > paths = new ArrayList<>();
    try {
      // TDLog.Log( TDLog.LOG_IO, "trd to svg. scrap file " + scrapfile );
      StringWriter sw = new StringWriter();
      PrintWriter pw = new PrintWriter(sw);
      FileInputStream fis = TDFile.getFileInputStream( TDPath.getTdrFile( scrapfile ) );
      BufferedInputStream b_fis = new BufferedInputStream( fis );
      DataInputStream dis = new DataInputStream( b_fis );
      int version = DrawingIO.skipTdrHeader( dis );
      // TDLog.v( "tdr to svg " + scrapfile + " delta " + dx + " " + dy + " Offset " + xoff + " " + yoff );

      DrawingPath path; // = null;
      boolean done = false;
      while ( ! done ) {
        int what = dis.read();
        // TDLog.v("TDR2SVG read code " + what );
        switch ( what ) {
          case 'N': // scrap index ( v. >= 401160 )
            // int scrap = 
              dis.readInt();
            break;
          case 'P':
            path = DrawingPointPath.loadDataStream( version, dis, dx, dy /*, null */ );
            if ( path != null) {
              if (TDSetting.mSvgGroups) {
                paths.add( path );
              } else {
                toSvg(pw, (DrawingPointPath) path, pathToColor(path), xoff, yoff);
              }
            }
            break;
          case 'T':
            path = DrawingLabelPath.loadDataStream( version, dis, dx, dy );
            if ( path != null) {
              if (TDSetting.mSvgGroups) {
                paths.add(path);
              } else {
                toSvg(pw, (DrawingLabelPath) path, pathToColor(path), xoff, yoff);
              }
            }
            break;
          case 'L':
            path = DrawingLinePath.loadDataStream( version, dis, dx, dy /*, null */ );
            if ( path != null) {
              if (TDSetting.mSvgGroups) {
                paths.add(path);
              } else {
                toSvg(pw, (DrawingLinePath) path, pathToColor(path), xoff, yoff);
              }
            }
            break;
          case 'A':
            path = DrawingAreaPath.loadDataStream( version, dis, dx, dy /*, null */ );
            if ( path != null) {
              if (TDSetting.mSvgGroups) {
                paths.add(path);
              } else {
                toSvg(pw, (DrawingAreaPath) path, pathToColor(path), xoff, yoff);
              }
            }
            break;
          case 'J':
            /* path = */ DrawingSpecialPath.loadDataStream( version, dis, dx, dy );
            break;
          case 'U':
            /* path = */ DrawingStationUser.loadDataStream( version, dis ); // consume DrawingStationName data
            break;
          case 'X':
            /* path = */ DrawingStationName.loadDataStream( version, dis ); // consume DrawingStationName data
            break;
          case 'Y':
            /* path = */ DrawingPhotoPath.loadDataStream( version, dis, dx, dy );
            break;
          case 'Z':
            /* path = */ DrawingAudioPath.loadDataStream( version, dis, dx, dy );
            break;
          // case 'G':
          //   DrawingFixedName.loadDataStream( version, dis ); // consume DrawingFixedName data
          //   break;
          case 'F':
            done = true;
            break;
          default:
            TDLog.e("TDR2SVG Error. unexpected code=" + what );
            return;
        }
      }
      if ( ! TDSetting.mSvgGroups ) {
        out.write( sw.getBuffer().toString() );
        out.flush();
      }
    } catch ( FileNotFoundException e ) { // this is OK
    } catch ( IOException e ) {
      e.printStackTrace();
    }
    if (TDSetting.mSvgGroups) {
      writeScrapContent(out, paths, scrapId, xoff, yoff, false);
    }
  }

  /**
   * Aggregates points, lines and areas in groups by their types.
   * @param paths paths to be classified
   * @returns SvgGroupedPaths with the paths separated in groups
   */
  protected SvgGroupedPaths separatePathsInGroups(ArrayList< DrawingPath > paths)
  {
    SvgGroupedPaths groupedPaths = new SvgGroupedPaths();

    for ( DrawingPath path : paths ) {
      switch ( path.mType ) {
        case DrawingPath.DRAWING_PATH_POINT:
          DrawingPointPath point = (DrawingPointPath)path;
          // if ( BrushManager.isPointReference( idx ) ) break; // TDSKETCH
          if ( BrushManager.isPointSection( point.mPointType ) ) {
            groupedPaths.xsectionsPoints.add( point );
          } else {
            String pointTypeName = TDSetting.mSvgGroups ? point.getFullThNameEscapedColon() : ALL;
            if ( ! groupedPaths.points.containsKey( pointTypeName ) ) {
              groupedPaths.points.put( pointTypeName, new ArrayList< DrawingPath >() );
            }
            groupedPaths.points.get( pointTypeName ).add( point );
          }
          break;
        case DrawingPath.DRAWING_PATH_LINE:
          DrawingLinePath line = (DrawingLinePath)path;
          String lineTypeName = TDSetting.mSvgGroups ? line.getFullThNameEscapedColon() : ALL;
          if ( ! groupedPaths.lines.containsKey( lineTypeName ) ) {
            groupedPaths.lines.put( lineTypeName, new ArrayList< DrawingPath >() );
          }
          groupedPaths.lines.get( lineTypeName ).add( line );
          break;
        case DrawingPath.DRAWING_PATH_AREA:
          DrawingAreaPath area = (DrawingAreaPath)path;
          String areaTypeName = TDSetting.mSvgGroups ? area.getFullThNameEscapedColon() : ALL;
          if ( ! groupedPaths.areas.containsKey( areaTypeName ) ) {
            groupedPaths.areas.put( areaTypeName, new ArrayList< DrawingPath >() );
          }
          groupedPaths.areas.get( areaTypeName ).add( area );
          break;
      }
    }
    return groupedPaths;
  }

  /**
   * Orders the types of symbols in reverse alphabetical order.
   * @param types a set with the types that should be ordered
   * @return ArrayList<String> with the ordered types
   */
  protected ArrayList< String > orderSymbolTypes(Set< String > types)
  {
    ArrayList< String > orderedTypes = new ArrayList<>( types );
    Collections.sort( orderedTypes, String.CASE_INSENSITIVE_ORDER );
    Collections.reverse( orderedTypes );
    return orderedTypes;
  }

  /**
   * Writes the content of a scrap to the BufferedWriter provided.
   * @param out BufferedWriter to write the content to
   * @param paths paths to be written
   * @param scrapId scrap id
   * @param xoff X offset
   * @param yoff Y offset
   * @param writeXSectionsContents whether xsections should be included in the output
   */
  protected void writeScrapContent( BufferedWriter out, ArrayList< DrawingPath > paths, String scrapId, float xoff, float yoff, boolean writeXSectionsContents )
  {
    SvgGroupedPaths gps = separatePathsInGroups(paths);
    final ArrayList< XSection > xsections = new ArrayList<>();

    try {
      // TDLog.v( "SVG paths " + paths.size() + " points" );
      if ( ! gps.points.isEmpty() ) {
        out.write("<g id=\"points-" + scrapId + "\"" + group_mode_open);
        ArrayList < String > pointTypes = orderSymbolTypes( gps.points.keySet() );
        for ( String pointTypeName : pointTypes ) {
          ArrayList< DrawingPath > pointList = gps.points.get(pointTypeName);
          if ( TDSetting.mSvgGroups ) out.write("<g id=\"points-" + pointTypeName + "-" + scrapId + "\"" + group_mode_open);
          for (DrawingPath item : pointList) {
            DrawingPointPath point = (DrawingPointPath)item;
            StringWriter sw53 = new StringWriter();
            PrintWriter pw53  = new PrintWriter(sw53);
            toSvg( pw53, point, pathToColor(point), xoff, yoff );
            out.write( sw53.getBuffer().toString() );
          }
          if ( TDSetting.mSvgGroups ) out.write( end_grp ); // point-
        }
        out.write( end_grp ); // points
        out.flush();
      }

      if ( ! gps.lines.isEmpty() ) {
        out.write("<g id=\"lines-" + scrapId + "\"" + group_mode_open);
        ArrayList < String > lineTypes = orderSymbolTypes( gps.lines.keySet() );
        for ( String lineTypeName : lineTypes ) {
          if ( TDSetting.mSvgGroups ) out.write("<g id=\"lines-" + lineTypeName + "-" + scrapId + "\"" + group_mode_open );
          ArrayList< DrawingPath > lineList = gps.lines.get(lineTypeName);
          for (DrawingPath item : lineList) {
            DrawingLinePath line = (DrawingLinePath)item;
            StringWriter sw54 = new StringWriter();
            PrintWriter pw54  = new PrintWriter(sw54);
            toSvg( pw54, line, pathToColor(line), xoff, yoff );
            out.write( sw54.getBuffer().toString() );
          }
          if ( TDSetting.mSvgGroups ) out.write( end_grp ); // line-
        }
        out.write( end_grp ); // lines-
        out.flush();
      }

      if ( ! gps.areas.isEmpty() ) {
        out.write("<g id=\"areas-" + scrapId + "\"" + group_mode_open);
        ArrayList < String > areaTypes = orderSymbolTypes( gps.areas.keySet() );
        for ( String areaTypeName : areaTypes ) {
          if ( TDSetting.mSvgGroups ) out.write("<g id=\"areas-" + areaTypeName + "-" + scrapId + "\"" + group_mode_open);
          ArrayList< DrawingPath > areaList = gps.areas.get(areaTypeName);
          for (DrawingPath item : areaList) {
            DrawingAreaPath area = (DrawingAreaPath)item;
            StringWriter sw55 = new StringWriter();
            PrintWriter pw55  = new PrintWriter(sw55);
            toSvg( pw55, area, pathToColor(area), xoff, yoff );
            out.write( sw55.getBuffer().toString() );
          }
          if ( TDSetting.mSvgGroups ) out.write( end_grp ); // area-
        }
        out.write( end_grp ); // areas-
        out.flush();
      }

      if ( ! gps.xsectionsPoints.isEmpty() ) {
        out.write("<g id=\"xsection-links-" + scrapId + "\"" + group_mode_open);
        for (DrawingPointPath point : gps.xsectionsPoints) {
          float xx = point.cx;
          float yy = point.cy;
          if ( TDSetting.mAutoXSections ) {
            // FIXME GET_OPTION
            String scrapname = TDUtil.replacePrefix( TDInstance.survey, point.getOption( TDString.OPTION_SCRAP ) );
            XSection xsection = null;
            if ( writeXSectionsContents && ( scrapname != null ) ) {
              String scrapfile = scrapname + ".tdr";
              xsection = new XSection( scrapfile, xx- DrawingUtil.CENTER_X, yy-DrawingUtil.CENTER_Y );
              xsections.add( xsection );
            }
            IDrawingLink link = point.mLink; // FIXME Link could be stored in the XSection and written with it
            if ( link != null && xsection != null ) {
              float x1 = (xoff + xx) * TDSetting.mToSvg;
              float y1 = (yoff + yy) * TDSetting.mToSvg;
              float x2 = (xoff + link.getLinkX() ) * TDSetting.mToSvg;
              float y2 = (yoff + link.getLinkY() ) * TDSetting.mToSvg;
              StringWriter sw52 = new StringWriter();
              PrintWriter pw52  = new PrintWriter(sw52);
              pw52.format(Locale.US, "<line x1=\"%f\" y1=\"%f\" x2=\"%f\" y2=\"%f\"", x1, y1, x2, y2 );
              pw52.format(Locale.US, " class=\"link\" style=\"fill:none;stroke:brown;stroke-width:%.2f\" />\n", TDSetting.mSvgShotStroke );
              out.write( sw52.getBuffer().toString() );
            }
          } else {
            final StringWriter sw52 = new StringWriter();
            final PrintWriter pw52  = new PrintWriter(sw52);
            printPointWithCXCY( pw52, "<circle", xoff+xx, yoff+yy );
            pw52.format(Locale.US, " r=\"%.2f\" ", RADIUS );
            // if ( TDSetting.mCanClass ) { // FIXME_CLASS
              pw52.format(Locale.US, " class=\"circle-label\" />\n" );
            // } else {
            //   pw52.format(Locale.US, " style=\"fill:grey;stroke:black;stroke-width:%.2f\" />\n", TDSetting.mSvgLabelStroke );
            // }
            out.write( sw52.getBuffer().toString() );
          }
        }
        out.write( end_grp ); // xsection_links
        out.flush();
      }

      if ( ! xsections.isEmpty() ) {
        // TDLog.v( "SVG xsections " + xsections.size() );
        out.write("<g id=\"xsection-scraps\"" + group_mode_open);
        for (XSection xsection : xsections) {
          writeXSection( out, xsection, xoff, yoff );
        }
        out.write(end_grp); // xsection_scraps
        out.flush();
      }
    } catch ( IOException e ) {
      TDLog.e( "SVG io-exception " + e.getMessage() );
    }
  }

  protected void writeGrid( BufferedWriter out, DrawingCommandManager plot, float xoff, float yoff, float xmin, float ymin, float xmax, float ymax ) throws IOException
  {
    // TDLog.v( "SVG grid");
    out.write("<g id=\"grid\" style=\"fill:none;stroke-opacity:0.4\" >\n");
    printSvgGrid( out, plot.getGrid1(),   "grid1",   "999999", 0.4f, xoff, yoff, xmin, xmax, ymin, ymax );
    printSvgGrid( out, plot.getGrid10(),  "grid10",  "666666", 0.6f, xoff, yoff, xmin, xmax, ymin, ymax );
    printSvgGrid( out, plot.getGrid100(), "grid100", "333333", 0.8f, xoff, yoff, xmin, xmax, ymin, ymax );
    out.write( end_grp ); // grid
  }

  /** 
   * @param out   output writer
   * @param x     X position (offset.X + center.X)
   * @param y     Y position
   */
  protected void writeOrigin( BufferedWriter out, float x, float y )
  {
    float delta = TDSetting.mSvgStationSize * 0.8f;
    // TDLog.v( "SVG grid");
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      // pw.format(Locale.US, "  <path class=\"%s\" d=\"", id ); 
      pw.format(Locale.US, "  <path d=\"" ); 
    // } else {
    //   pw.format(Locale.US, "  <path stroke-width=\"%.2f\" stroke=\"#%s\" d=\"", TDSetting.mSvgGridStroke, "ff9900" );
    // }
    printPoint( pw, "M",  x+delta, y );
    printPoint( pw, " L", x-delta, y );
    printPoint( pw, "M",  x, y+delta );
    printPoint( pw, " L", x, y-delta );
    pw.format("\" />\n");
    try {
      out.write("<g id=\"origin\" class=\"origin\" style=\"fill:none;stroke-opacity:0.8\" >\n");
      out.write( sw.getBuffer().toString() );
      out.write( end_grp ); // origin
      out.flush();
    } catch ( IOException e ) {
      TDLog.e( "SVG origin io-exception " + e.getMessage() );
    }
  }
 
 
  // strings

  protected static final String svg_header = "<svg xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:cc=\"http://creativecommons.org/ns#\" xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" xmlns:svg=\"http://www.w3.org/2000/svg\" xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" xmlns:sodipodi=\"http://sodipodi.sourceforge.net/DTD/sodipodi-0.dtd\" xmlns:inkscape=\"http://www.inkscape.org/namespaces/inkscape\" \n"; // issue 172 drop xmlns:i=\"http://ns.adobe.com/AdobeIllustrator/10.0/\" 

  protected static final String sodipodi = "<sodipodi:namedview pagecolor=\"#ffffff\" bordercolor=\"#666666\" borderopacity=\"1\" objecttolerance=\"10\" gridtolerance=\"10\" guidetolerance=\"10\" inkscape:pageopacity=\"0\" inkscape:pageshadow=\"2\" inkscape:window-width=\"auto\" inkscape:window-height=\"auto\" id=\"namedview48\" showgrid=\"false\" inkscape:zoom=\"1\" inkscape:cx=\"auto\" inkscape:cy=\"auto\" inkscape:window-x=\"0\" inkscape:window-y=\"0\" inkscape:window-maximized=\"1\" inkscape:current-layer=\"w2d-Walls-shp\" showborder=\"false\"/>\n";


  /** write styles and markers
   * @param out    writer
   * @param pts    set of point symbols used in the sketch
   * @param lns    set of line symbols used in the sketch
   * @param ars    set of area symbols used in the sketch
   */
  protected void writeDefs( BufferedWriter out, Set<SymbolPoint> pts, Set<SymbolLine> lns, Set<SymbolArea> ars ) throws IOException
  {
    // TDLog.v("SVG scale " + TDSetting.mToSvg );
    // scale 1:100 corresponds to mToSvg 1.8897638
    //       1:200                       0.9448819
    String grid_width  = String.format( Locale.US, "stroke-width: %.2f; fill: none; } \n", TDSetting.mSvgGridStroke );
    String label_width = String.format( Locale.US, "stroke-width: %.2f; } \n", TDSetting.mSvgLabelStroke );
    String point_width = String.format( Locale.US, "stroke-width: %.2f; } \n", TDSetting.mSvgPointStroke );
    String triangle_width = String.format( Locale.US, "stroke-width: %.2f; } \n", TDSetting.mSvgPointStroke );
    String shot_width  = String.format( Locale.US, "stroke-width: %.2f; } \n", TDSetting.mSvgShotStroke );
    String text_size   = String.format( Locale.US, "font-size: %d; } \n", TDSetting.mSvgStationSize );

    String end_stroke_width = String.format( Locale.US, "stroke-width=\"%.2f\" />\n", TDSetting.mSvgShotStroke );

    out.write( "<defs>\n");
    out.write( "<style type=\"text/css\" id=\"style-grid\"> \n"); // FIXME_CLASS
    out.write( ".grid1 { stroke: #999999; stroke-opacity: 0.4; ");   out.write( grid_width );
    out.write( ".grid10 { stroke: #666666; stroke-opacity: 0.6; ");  out.write( grid_width );
    out.write( ".grid100 { stroke: #333333; stroke-opacity: 0.8; "); out.write( grid_width );
    out.write( ".origin { stroke: #ffcc00; stroke-opacity: 0.8; "); out.write( grid_width );
    out.write( ".p-label { stroke: black; fill: black; "); out.write( label_width );
    out.write( ".point { stroke: black; fill: none; " );   out.write( point_width );
    out.write( ".legs { stroke: #882222; stroke-opacity: 0.6; fill: none; "); out.write( shot_width );
    out.write( ".splays { stroke: grey; stroke-opacity: 0.4; fill: none; "); out.write( shot_width ); 
    out.write( ".h-splays { stroke: lightseagreen; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".v-splays { stroke: lightsteelgreen; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".x-splays { stroke: lightseablue; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".splays-f { stroke: #ffee44; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".splays-r { stroke: #ee44ff; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".splays-b { stroke: #66ccee; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".splays-g { stroke: #77ff77; stroke-opacity: 0.4; fill: none; "); out.write( shot_width );
    out.write( ".stations { stroke: none; text-anchor: middle; "); out.write( text_size );
    out.write( ".triangle { stroke: red;  fill: none; ");          out.write( triangle_width );
    out.write( ".circle-point { stroke: black;  fill: none; ");    out.write( point_width );
    out.write( ".circle-label { stroke: black;  fill: grey; ");    out.write( label_width );
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      float line_stroke = TDSetting.mSvgLineStroke;
      for ( SymbolLine ln : lns ) {
        out.write( 
          String.format( Locale.US, ".l-%s { stroke: %s; stroke-width: %.2f; stroke-opacity: 1.0; fill: none; } \n",
          ln.getFullThNameEscapedColon(), pathToColor( ln.getColor( 0 ) ), line_stroke ) );
      }
      for ( SymbolArea ar : ars ) {

        String color = pathToColor( ar.getColor( 0 ) );
        out.write( 
          String.format( Locale.US, ".a-%s { stroke: %s; stroke-width: %.2f; stroke-opacity: 1.0; fill: %s; fill-opacity: 0.5; } \n",
          ar.getFullThNameEscapedColon(), color, line_stroke, color ) );
      }
    // }
    out.write( "</style> \n");
    out.write( "<marker id=\"Station\" viewBox=\"0 0 100 100\" refX=\"50\" refY=\"50\" markerUnits=\"strokeWidth\" markerWidth=\"40\" markerHeight=\"24\" orient=\"0\" >\n");
    out.write( "<path d=\"M 0 80 L 100 80 L 50 0 z\" stroke=\"black\" fill=\"none\" "); out.write( end_stroke_width );
    out.write( "</marker>\n");
    out.write( "<marker id=\"Triangle\" viewBox=\"0 0 10 10\" refX=\"0\" refY=\"5\" markerUnits=\"strokeWidth\" markerWidth=\"4\" markerHeight=\"3\" orient=\"auto\" >\n");
    out.write( "<path d=\"M 0 0 L 10 5 L 0 10 z\" />\n");
    out.write( "</marker>\n"); 
    out.write( "<marker id=\"Circle\" markerWidth=\"20\" markerHeight=\"20\" viewBox=\"0 0 40 40\" refX=\"10\" refY=\"10\">\n");
    out.write( "<circle cx=\"10\" cy=\"10\" r=\"10\" fill=\"red\" />\n");
    out.write( "</marker>\n"); 
    // if ( TDSetting.mSvgLineDirection ) {
      StringWriter swD = new StringWriter();
      PrintWriter pwD  = new PrintWriter(swD);
      pwD.format(Locale.US,
        "<marker id=\"dir\" viewBox=\"0 0 10 30\"  orient=\"auto\" markerUnits=\"strokeWidth\" markerWidth=\"4\" refX=\"0\" refY=\"30\" markerHeight=\"30\" stroke=\"#cccc3a\" stroke-width=\"%.2f\" stroke-opacity=\"1.0\" fill=\"none\" >\n", TDSetting.mSvgLineDirStroke );
      pwD.format("<line x1=\"0\" y1=\"0\" x2=\"0\" y2=\"30\" />\n" );
      pwD.format("</marker>\n");
      pwD.format(Locale.US,
        "<marker id=\"rev\" viewBox=\"0 0 10 30\"  orient=\"auto\" markerUnits=\"strokeWidth\" markerWidth=\"4\" refX=\"0\" refY=\"0\" markerHeight=\"30\" stroke=\"#cccc3a\" stroke-width=\"%.2f\" stroke-opacity=\"1.0\" fill=\"none\" >\n", TDSetting.mSvgLineDirStroke );
      pwD.format("<line x1=\"0\" y1=\"0\" x2=\"0\" y2=\"30\" />\n" );
      pwD.format("</marker>\n");
      out.write( swD.getBuffer().toString() );
    // }
    out.flush();

    for ( SymbolPoint pt : pts ) {
      String name = pt.getFullThNameEscapedColon();
      int color = pt.getColor( 0xff000000 );
      String stroke = String.format( Locale.US, "stroke-width=\"0.3\" fill=\"none\" stroke=\"%s\" stroke-opacity=\"1.0\" />\n", pathToColor( color ) );
      // TDLog.v("SVG point marker " + pt.getFullThNameEscapedColon() );
      // "    <marker id=\"" + name + "\" markerWidth=\"40\" markerHeight=\"40\" viewBox=\"0 0 40 40\" refX=\"20\" refY=\"20\" orient=\"auto\" markerUnits=\"strokeWidth\" >\n");
      // FIXME_SYMBOL
      // out.write(
      //   String.format(Locale.US, "    <marker id=\"%s\" markerWidth=\"%d\" markerHeight=\"%d\" viewBox=\"%s\" refX=\"%d\" refY=\"%d\" orient=\"auto\" markerUnits=\"strokeWidth\" >\n",
      //   name, SymbolPoint.SVG_M_SIDE, SymbolPoint.SVG_M_SIDE, SymbolPoint.SVG_M_VBOX, SymbolPoint.SVG_M_REF, SymbolPoint.SVG_M_REF ) );
      // out.write( "      " );
      // out.write( pt.getSvg().replaceAll("/>", stroke ) );
      // out.write( "    </marker>\n");
      out.write( String.format(Locale.US, "<symbol id=\"%s\" viewBox=\"%s\" preserveAspectRatio=\"xMidyMid meet\" >\n", name, SymbolPoint.SVG_M_VBOX ) );
      out.write( pt.getSvg() );
      out.write("\n");
      out.write("</symbol>\n");
    }
    out.write( "</defs>\n");
    out.flush();
  }

  static String widthHeight( float width, float height ) 
  {
    if ( width <= 0 ) {
      return "width=\"auto\" height=\"auto\"\n"; 
    }
    int w = (int)(width*TDSetting.mToSvg);
    int h = (int)(height*TDSetting.mToSvg);
    return String.format(Locale.US, " width=\"%dpx\" height=\"%dpx\" viewBox=\"0 0 %d %d\"\n", w, h, w, h );
  }

  protected void writeXSection( BufferedWriter out, XSection xsection, float xoff, float yoff ) throws IOException
  {
    // TDLog.v( "SVG xsection " + xsection.mFilename + " " + xsection.mX + " " + xsection.mY );
    StringWriter sw7 = new StringWriter();
    PrintWriter pw7 = new PrintWriter(sw7);
    pw7.format("<g id=\"xsection-%s\"" + group_mode_open, xsection.mFilename);
    out.write(sw7.getBuffer().toString());
    writeXSectionToSvg(out, xsection.mFilename, xsection.mFilename, xsection.mX, xsection.mY, xoff, yoff);
    out.write(end_grp); 
    out.flush();
  }

  protected void writeStations( BufferedWriter out, DrawingCommandManager plot, float xoff, float yoff ) throws IOException
  {
    out.write("<g id=\"stations\"" + group_mode_open);
    if ( TDSetting.mAutoStations ) {
      if ( TDSetting.mSvgStations ) {
        for ( DrawingStationName name : plot.getStations() ) { // auto-stations
          StringWriter sw61 = new StringWriter();
          PrintWriter pw61  = new PrintWriter(sw61);
          toSvg( pw61, name, xoff, yoff );
          out.write( sw61.getBuffer().toString() );
        }
      }
    } else if ( plot.hasUserStations() ) {
      for (DrawingStationUser st_path : plot.getUserStations()) { // user-chosen
        StringWriter sw62 = new StringWriter();
        PrintWriter pw62 = new PrintWriter(sw62);
        toSvg(pw62, st_path, xoff, yoff);
        out.write(sw62.getBuffer().toString());
      }
    }
    out.write(end_grp); // stations
    out.flush();
  }

  /** write a label to a writer
   * @param pw      writer
   * @param label   label point
   * @param xoff    X offset
   * @param yoff    Y offset
   */
  static protected void writeLabel( PrintWriter pw, DrawingLabelPath point, float xoff, float yoff )
  {
    String text = TDString.replaceNul( point.getPointText() );
    if ( text == null ) return;
    float scale = point.getScaleValue();
    float o = (float)(point.mOrientation);
    float s = LABEL_SCALE * TDMath.sind( o ) * scale;
    float c = LABEL_SCALE * TDMath.cosd( o ) * scale;
    printPointWithXY( pw, "<text", 0, 0 );
    pw.format(Locale.US, " font-size=\"%.2f\"", TDSetting.mSvgLabelSize * scale );
    // if ( TDSetting.mCanClass ) { // FIXME_CLASS
      pw.format( " class=\"p-label\"" );
    // } else {
    //   pw.format(Locale.US, " style=\"fill:black;stroke:black;stroke-width:%.2f\"", TDSetting.mSvgLabelStroke * scale );
    // }
    printMatrix( pw, c, s, (xoff+point.cx), (yoff+point.cy) );
    pw.format( " >%s</text>\n", TDExporter.toXml( text ) );
  }

  // /** write a label to a writer
  //  * @param pw      writer
  //  * @param label   label point
  //  * @param xoff    X offset
  //  * @param yoff    Y offset
  //  * @note used only by DrawingSvgWalls
  //  */
  // static protected void toSvgLabel( PrintWriter pw, DrawingLabelPath label, float xoff, float yoff )
  // {
  //   String text = TDString.replaceNul( label.getPointText() );
  //   if ( text == null ) return;
  //   // String name = label.getThName();
  //   float scale = label.getScaleValue();
  //   // TDLog.v("label: " + name + " " + scale + " text " + text );
  //   // pw.format("<!-- label %s -->\n", name );
  //   // if ( name.equals( SymbolLibrary.LABEL ) ) {
  //     printPointWithXY( pw, "<text", xoff+label.cx, yoff+label.cy );
  //     pw.format(Locale.US, " transform=\"rotate(%.0f)\" font-size=\"%.1f\"", label.mOrientation, TDSetting.mSvgLabelSize * scale );
  //     // if ( TDSetting.mCanClass ) { // FIXME_CLASS
  //       pw.format(Locale.US, " class=\"p-label\">%s</text>\n", text );
  //     // } else {
  //     //   pw.format(Locale.US, " style=\"fill:black;stroke:black;stroke-width:%.2f\">%s</text>\n", TDSetting.mSvgLabelStroke, text );
  //     // }
  //   // }
  // }
}
