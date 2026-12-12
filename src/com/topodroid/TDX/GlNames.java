/** @file GlNames.java
 *
 * @author marco corvi
 * @date may 2020
 *
 * @brief Cave3D station names
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

// import com.topodroid.c3in.ParserBluetooth;
// import com.topodroid.c3in.ParserSketch;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDUtil;
import com.topodroid.prefs.TDSetting;
import com.topodroid.math.Vector3D;

import java.nio.FloatBuffer;
// import java.nio.ShortBuffer;

import android.opengl.GLES20;
import android.opengl.Matrix;
import android.content.Context;

import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Canvas;
import android.graphics.Bitmap;

import java.util.ArrayList;

public class GlNames extends GlShape
{
  private final static String TAG = "GL NAMES ";

  private final static int ACTIVE_TEXTURE = GLES20.GL_TEXTURE0;
  private final static int NN = 6; // 2 triangles (3 vertex per triangle)

  // static final int STATION_NONE  = 0;
  static final int STATION_POINT = 1;
  static final int STATION_NAME  = 2;
  static final int STATION_LEG   = 3;
  // static final int STATION_ALL   = 3; 
  static final int STATION_MAX   = 4; // skip station_all

  static boolean showStations = false;
  static int stationMode = STATION_POINT;     // show_stations;

  public static boolean mNamesVisible = false;

  private DataBuffer mDataBuffer = null;
  private DataBuffer mVisibilityBuffer = null;
  private FloatBuffer visibilityBuffer = null;

  /** reset the stations display-mode
   */
  static void resetStations()
  {
    showStations = false;
    stationMode = STATION_POINT; 
  }

  static boolean isStationNames() { return stationMode == STATION_NAME; }

  // /** cycle among the stations display-mode
  //  */
  // static void toggleStations() 
  // { 
  //   stationMode = (stationMode + 1)%STATION_MAX; 
  //   // TDLog.v( TAG + "station mode " + stationMode + " station_points " + GlModel.mStationPoints ); 
  //   if ( stationMode == STATION_LEG ) {
  //     if ( ! ( TDLevel.overTester && TDSetting.m3Dsketch ) ) { stationMode = (stationMode + 1)%STATION_MAX; }
  //     else { TDLog.v( TAG + "Station LEG"); }
  //   }
  //   if ( GlModel.mStationPoints && ((stationMode % 2) == 1) ) stationMode = (stationMode + 1)%STATION_MAX; 
  //   // if ( ! hasNames() ) stationMode = STATION_NONE;
  // } 

  static void setShowStations( boolean show_stations, boolean show_names )
  {
    showStations = show_stations;
    stationMode  = show_names ? STATION_NAME : STATION_POINT; // and STATION_LEG ???
  }
    

  /** highlight station search
   * @param prefix  prefix of station name
   */
  void highlightStations( String prefix ) 
  { 
    if ( prefix == null ) {
      mHighlightStations = null;
    } else {
      mHighlightStations = new ArrayList< Integer >();
      int k = 0;
      for ( GlName name : mNames ) {
        if ( name.startsWith( prefix ) ) mHighlightStations.add( Integer.valueOf(k) ); // lint: Use Integer.valueOf(k) instead
        ++k;
      }
    }
  }
      

  private boolean hasNames() { return nameBuffer != null; }

  /** @return the stations display-mode (1-3) if stations are shown, 0 otherwise
   */
  static int getStationMode() { return showStations ? stationMode : 0; }

  /** @return true if the stations diaplay-mode shows nothing
   * @note used by the renderer
   */
  static boolean hiddenStations() { return ! showStations; }

  /** @return true if the stations diaplay-mode shows names
   */
  private static boolean showStationNames()  { return showStations && stationMode == STATION_NAME; }

  /** @return true if the stations diaplay-mode shows dots
   */
  private static boolean showStationPoints() { return showStations && ( stationMode == STATION_POINT /* || stationMode == STATION_LEG */ ); }

  // ----------------------------------------
 
  private static class GlName
  {
    Vector3D pos; // XYZ OpenGL
    String   name;
    String   fullname;
    int      survey;   // survey index in Parser survey list
    boolean  highlight;

    GlName( double x, double y, double z, int s, String n, String fn )
    {
      pos = new Vector3D(x,y,z);
      survey = s;
      name = n;
      fullname = fn;
      highlight = false;
    }

    boolean startsWith( String prefix ) { return fullname.startsWith( prefix ); }
  }

  final static float TEXT_SIZE  = 5.0f;
  final static float POINT_SIZE = 8.0f;

  private static float mTextSizeP = 0.6f; // text size factor = 12 pt perspective
  private static float mTextSizeO = 0.3f; // text size factor = 12 pt perspective
  
  private int mHighlight = -1; // index of highlighted stations

  /** set the highlighted station
   * @param hl   highlighted station index
   */
  private void setHighlight( int hl ) { mHighlight = hl; }

  /** clear the highlighted station
   */
  void clearHighlight() { mHighlight = -1; }

  /** @return the vector of the highlighted station (or null if no station is highlighted)
   */
  Vector3D getCenter()
  {
    if ( mHighlight < 0 ) return null;
    int k = 4 * mHighlight;
    return new Vector3D( mData[k], mData[k+1], mData[k+2] );
  }

  private static float mPointSize  = POINT_SIZE;
  private static float mPointSize4 = 2 * POINT_SIZE;

  /** set the size of the points
   * @param size   point size
   */
  public static void setPointSize( float size )
  { 
    if ( size <= 1 ) return;
    // TDLog.v("GL NAME point size " + size );
    mPointSize  = size;
    mPointSize4 = 2*size;
  }

  /** set the size of the name text
   * @param size   text size
   */
  public static void setTextSize( int size ) 
  { 
    if ( size <= 1 ) return;
    mTextSizeP = size / 20.0f; 
    mTextSizeO = size / 40.0f;  // half size
    // TDLog.v( TAG + "text size " + mTextSizeP + " " + mTextSizeO );
  }

  final static int COORDS_PER_VERTEX = 3;
  final static int OFFSET_VERTEX     = 0;
  final static int STRIDE_VERTEX     = 12; // Float.BYTES * COORDS_PER_VERTEX;

  final static int COORDS_PER_DELTA  = 2;
  final static int COORDS_PER_TEXEL  = 2;
  final static int OFFSET_DELTA      = 0;
  final static int OFFSET_TEXEL      = 2;  // COORDS_PER_DELTA;
  final static int STRIDE_TEXEL      = 16; // Float.BYTES * (COORDS_PER_DELTA + COORDS_PER_TEXEL);

  final static int COORDS_PER_VISIBILITY = 1;
  final static int OFFSET_VISIBILITY     = 0;
  final static int STRIDE_VISIBILITY_1   = 4;  // Float.BYTES * COORDS_PER_VISIBILITY;
  final static int STRIDE_VISIBILITY_6   = 24;   // Float.BYTES * COORDS_PER_VISIBILITY;

  int offsetHighlight = 0;

  private FloatBuffer nameBuffer = null; // textures

  // private ArrayList< Vector3D > mPos;
  private ArrayList< GlName > mNames;
  private ArrayList< Integer > mHighlightStations = null;
  private int nameCount = 0;
  private float[] mData;
  private int mTexId = -1;
  private Bitmap mBitmap = null;
  static float[] mHLcolor = new float[4];
  // int mIncrement = 0;

  public float[] getVertexData() { return mData; }

  /** @return the number of (float) coords per vertex (3)
   */
  public static int getVertexSize()     { return 3; } // 3 floats per vertex

  /** @return the number of floats per vertex (4: 3 coords, 1 color )
   */
  public static int getVertexStride()   { return 4; } // 4 floats per vertex

  private boolean mIncremental = false;

  // FIXME INCREMENTAL increment
  /** cstr
   * @param ctx       context
   * @param increment increment for incremental buffers
   */
  GlNames( Context ctx, int increment ) 
  {
    super( ctx );
    // mPos   = new ArrayList< Vector3D >();
    mNames = new ArrayList< GlName >();
    mHLcolor[0] = 1.0f;
    mHLcolor[1] = 0.0f;
    mHLcolor[2] = 0.0f;
    mHLcolor[3] = 1.0f;
    // mIncrement = increment;
    if ( increment > 0 ) {
      mIncremental = true;
      // TDLog.v("NAMES uses DataBuffer " + increment );
      mDataBuffer = DataBuffer.createFloatBuffer( 3 * NN * increment );
      dataBuffer  = mDataBuffer.asFloat();
      mVisibilityBuffer = DataBuffer.createFloatBuffer( 6 * NN * increment );
      visibilityBuffer = mVisibilityBuffer.asFloat();
    }
  }

  /** set the highlight color
   * @param g   color (?)
   */
  static void setHLcolorG( float g ) { mHLcolor[1] = g; }

  /** add a name
   * @param pos      name position: (x,y,z) in world becomes (x-xmed, z-ymed, -y-zmed)
   * @param survey   survey index
   * @param name     short name
   * @param fullname complete name
   * @param xmed     center X coord (in OpenGL)
   * @param ymed     center Y coord
   * @param zmed     center Z coord
   */
  void addName( Vector3D pos, int survey, String name, String fullname, double xmed, double ymed, double zmed )
  {
    float cx = (float)( pos.x - xmed);
    float cy = (float)( pos.z - ymed);
    float cz = (float)(-pos.y - zmed);

    if ( mIncremental ) {
      // TDLog.v( TAG + "incremental-add " + name + " " + cx + " " + cy + " " + cz );
      Vector3D p = new Vector3D( pos.x-xmed, pos.z-ymed, -pos.y-zmed );
      addName( p, survey, name, fullname );
    } else {
      // TDLog.v( TAG + "direct-add " + name + " " + cx + " " + cy + " " + cz );
      // mNames.add( name );
      // mPos.add( new Vector3D( pos.x, pos.z, -pos.y) );
      mNames.add( new GlName( pos.x-xmed, pos.z-ymed, -pos.y-zmed, survey, name, fullname ) );
    }
  }

  // FIXME INCREMENTAL BLUETOOTH_COORDS
  // void addBluetoothName( Vector3D pos, int survey, String name, String fullname )
  // {
  //   // TDLog.v("NAMES add BT name " + name );
  //   Vector3D p = ParserBluetooth.bluetoothToVector( pos );
  //   addName( p, survey, name, fullname );
  // }

  /** add a name
   * @param p        name position: (x,y,z) in OpenGL
   * @param survey   survey index
   * @param name     short name
   * @param fullname complete name
   */
  private void addName( Vector3D p, int survey, String name, String fullname )
  {
    // TDLog.v( TAG + "2-add " + fullname );
    mNames.add( new GlName( p.x, p.y, p.z, survey, name, fullname ) );
    if ( mDataBuffer != null ) {
      float[] val = new float[ 3 * NN ];
      for (int j=0; j<NN; ++j ) {
        val[ 3*j   ] = (float)p.x;
        val[ 3*j+1 ] = (float)p.y;
        val[ 3*j+2 ] = (float)p.z;
      }
      mDataBuffer.addFloats( val );
      dataBuffer  = mDataBuffer.asFloat();
    }
    if ( mVisibilityBuffer != null ) {
      for ( int k=0; k<6; ++k ) mVisibilityBuffer.addFloat( 1.0f );
      visibilityBuffer = mVisibilityBuffer.asFloat();
    }
  }
    
  // --------------------------------------------------------
  /* LOG

  void logMinMax()
  {
    if ( TDUtil.isEmpty(mNames) ) return;
    double xmin, xmax, ymin, ymax, zmin, zmax;
    Vector3D v0 = mNames.get(0).pos;
    xmin = xmax = v0.x;
    ymin = ymax = v0.y;
    zmin = zmax = v0.z;
    for ( GlName name : mNames ) {
      Vector3D v = name.pos;
      if ( v.x < xmin ) { xmin = v.x; } else if ( v.x > xmax ) { xmax = v.x; }
      if ( v.y < ymin ) { ymin = v.y; } else if ( v.y > ymax ) { ymax = v.y; }
      if ( v.z < zmin ) { zmin = v.z; } else if ( v.z > zmax ) { zmax = v.z; }
    }
    // TDLog.v("size " + mNames.size() + " X " + xmin + " " + xmax + " Y " + ymin + " " + ymax + " Z " + zmin + " " + zmax );
  }
  */
  double xmin, xmax, ymin, ymax, zmin, zmax;
  
  double getXmin() { return xmin; }
  double getXmax() { return xmax; }
  double getYmin() { return ymin; }
  double getYmax() { return ymax; }
  double getZmin() { return zmin; }
  double getZmax() { return zmax; }

  /** compute the bounding box 
   */
  void computeBBox()
  {
    xmin = xmax = ymin = ymax = zmin = zmax = 0;
    if ( TDUtil.isEmpty(mNames) ) return;
    Vector3D v0 = mNames.get(0).pos;
    xmin = xmax = v0.x;
    ymin = ymax = v0.y;
    zmin = zmax = v0.z;
    for ( GlName name : mNames ) {
      Vector3D v = name.pos;
      if ( v.x < xmin ) { xmin = v.x; } else if ( v.x > xmax ) { xmax = v.x; }
      if ( v.y < ymin ) { ymin = v.y; } else if ( v.y > ymax ) { ymax = v.y; }
      if ( v.z < zmin ) { zmin = v.z; } else if ( v.z > zmax ) { zmax = v.z; }
    }
  }

  // ----------------------------------------------------
  // PROGRAM

  /** initialize the data structures
   */
  void initData( )
  {
    nameCount = mNames.size();
    // TDLog.v( TAG + "init data " + nameCount );
    if ( TDUtil.isEmpty(mNames) ) return;
    // FIXME INCREMENTAL : was initBuffer( Names )
    if ( mDataBuffer == null ) {
      initBuffer();
    } else {
      initTextureBuffer();
      initVisibilityBuffer();
    }
  }
      
  // ------------------------------------------------------
  // DRAW

  /** unbind the texture
   * @note force texture rebind 
   */
  void unbindTexture() 
  {
    if ( TDUtil.isEmpty(mNames) ) return;
    if ( mTexId < 0 ) return;
    // TDLog.v( TAG + "Unbind text texture " + mTexId );
    GL.unbindTextTexture( mTexId );
    mTexId = -1;
  }

  /** draw the stations
   * @param mvpMatrix   MVP (model-view-project) matrix
   */
  void draw( float[] mvpMatrix )
  {
    if ( ! showStations || TDUtil.isEmpty(mNames) ) {
      // TDLog.v( TAG + "nothing to draw"); 
      return;
    }
    if ( showStationNames() ) {
      //   Bitmap bitmap = BitmapFactory.decodeStream( is );
      //   byte[] buffer = new byte[ bitmap.getWidth() * bitmap.getHeight() );
      //   ... fill buffer with pixels values
      //   ByteBuffer alphaBuffer = ByteBuffer.allocateDirect( bitmap.getWidth() * bitmap.getHeight() );
      //   alphaBuffer.put( buffer ).position( 0 );
      //   GLES20.glGenTextures( 1, textureId, 0 );
      //   GLES20.glBindTexture( GLES20.GL_TEXTURE_2D, textureId[0] )
      //                        target               level  intern_format width              height             border    format      type                     buffer
      //   GLES20.glTexImage2D( GLES20.GL_TEXTURE_2D, 0, GLES20.GL_ALPHA, bitmap.getWidth(), bitmap.gertHeight(), 0, GLES20.GL_ALPHA, GLES20.GL_UNSYGNED_BYTE, alphaBuffer );
      //   GLES20.glTexParamateri( GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR );
      //   GLES20.glTexParamateri( GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR );
      //   GLES20.glTexParamateri( GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE );
      //   GLES20.glTexParamateri( GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE );
      // return textureId[0];
      // ------- BIND TEXT BITMAP
      synchronized( this ) {
        if ( mBitmap != null ) {
          if ( mTexId < 0 ) {
            GLES20.glActiveTexture( GLES20.GL_TEXTURE0 );
            mTexId = GL.bindTextTexture( mBitmap );
            // TDLog.v( TAG + "bound texture Id " + mTexId );
          }
        // } else {
        //   TDLog.e( TAG + "null bitmap");
        }
      }
      GL.useProgram( mProgram );
      bindData( mvpMatrix ); 
      GL.drawTriangle( 0, nameCount*2 );
      if ( mHighlight >= 0 && mHighlight < nameCount ) {
        // TDLog.v("box-highlight " + mHighlight + " " + mNames.get( mHighlight ).name );
        GL.useProgram( mProgramHL );
        bindDataHL( mvpMatrix ); 
        GL.drawLineLoop( mHighlight*6, 6 );
      }
    } else if ( showStationPoints() ) {
      GL.useProgram( mProgramPos );
      bindDataPos( mvpMatrix );
      GL.drawPoint( 0, nameCount );
      if ( mHighlight >= 0 && mHighlight < nameCount ) {
        // TDLog.v("point-highlight " + mHighlight + " " + mNames.get( mHighlight ).name );
        GL.useProgram( mProgramPosHL );
        bindDataPosHL( mvpMatrix ); 
        GL.drawPoint( mHighlight, 1 ); // use geometry shader
      } else if ( mHighlightStations != null ) {
        GL.useProgram( mProgramPosHL );
        bindDataPosHL( mvpMatrix ); 
        for ( Integer k: mHighlightStations ) GL.drawPoint( k.intValue(), 1 );
      }
    }
    // GLES20.glActiveTexture( 0 ); // ADDED-PHOTO

    // unbindData();
  }
  
  /** toggle the display of the line segments
   * @param visible   array of visibility flags
   * @note hide/show is achieved using color alpha (0 hide, 1 show)
   */
  void hideOrShow( boolean[] visible )
  {
    if ( visibilityBuffer == null || visible == null ) return;
    // TDLog.v("Name hide/show " + nameCount + " vis " + visible.length );
    int k = 0; // index in the visibility buffer
    for ( int i = 0; i<nameCount; ++i ) {
      GlName name = mNames.get( i );
      if ( name.survey >= 0 && name.survey < visible.length ) {
        if ( visible[ name.survey ] ) {
          for ( int j=0; j<6; ++j ) { visibilityBuffer.put( k, 1.0f ); ++k; }
        } else {
          for ( int j=0; j<6; ++j ) { visibilityBuffer.put( k, 0.0f ); ++k; }
        }
      } else {
        k += 6;
      }
    }
  }

  private void bindData( float[] mvpMatrix )
  {
    if ( dataBuffer != null ) {
      GL.setAttributePointer( mAPosition, dataBuffer, OFFSET_VERTEX, COORDS_PER_VERTEX, STRIDE_VERTEX );
    }
    if ( nameBuffer != null ) {
      GL.setAttributePointer( mADelta,    nameBuffer, OFFSET_DELTA,  COORDS_PER_DELTA,  STRIDE_TEXEL );
      GL.setAttributePointer( mATexCoord, nameBuffer, OFFSET_TEXEL,  COORDS_PER_TEXEL,  STRIDE_TEXEL );
    }
    if ( ! mNamesVisible && TDandroid.ABOVE_API_28 ) {
      // TDLog.v( TAG + "bind data ABOVE API 28");
      if ( visibilityBuffer != null ) {
        GL.setAttributePointer( mAVisible, visibilityBuffer, OFFSET_VISIBILITY, COORDS_PER_VISIBILITY, STRIDE_VISIBILITY_1 );
      }
    }
    if ( GlRenderer.projectionMode == GlRenderer.PROJ_PERSPECTIVE ) {
      GL.setUniform( mUTextSize, mTextSizeP );
    } else {
      GL.setUniform( mUTextSize, mTextSizeO );
    }

    GL.setUniformTexture( mUTexUnit, 0 );
    if ( mTexId >= 0 ) {
      GLES20.glActiveTexture( GLES20.GL_TEXTURE0 );
      GLES20.glBindTexture( GLES20.GL_TEXTURE_2D, mTexId ); // texture-id from load-texture
      // TDLog.v( TAG + "bind TEXT to texture_0 id " + mTexId );
    }
    GL.setUniformMatrix( mUMVPMatrix, mvpMatrix );
  }

  private void bindDataHL( float[] mvpMatrix ) 
  {
    if ( dataBuffer != null ) {
      GL.setAttributePointer( mAPositionHL, dataBuffer, OFFSET_VERTEX, COORDS_PER_VERTEX, STRIDE_VERTEX );
    }
    if ( nameBuffer != null ) {
      GL.setAttributePointer( mADeltaHL,    nameBuffer, OFFSET_DELTA,  COORDS_PER_DELTA,  STRIDE_TEXEL );
    }
    if ( ! mNamesVisible && TDandroid.ABOVE_API_28 ) {
      // TDLog.v( TAG + "bind data HL ABOVE API 28");
      if ( visibilityBuffer != null ) {
        GL.setAttributePointer( mAVisible, visibilityBuffer, OFFSET_VISIBILITY, COORDS_PER_VISIBILITY, STRIDE_VISIBILITY_1 );
      }
    }
    if ( GlRenderer.projectionMode == GlRenderer.PROJ_PERSPECTIVE ) {
      GL.setUniform( mUTextSizeHL, mTextSizeP );
    } else {
      GL.setUniform( mUTextSizeHL, mTextSizeO );
    }
    GL.setUniformMatrix( mUMVPMatrixHL, mvpMatrix );
    GL.setUniformVector( mUColorHL, mHLcolor );
  }

  private void bindDataPos( float[] mvpMatrix )
  {
    float[] color = TglColor.ColorStation;
    if ( dataBuffer != null ) {
      GL.setAttributePointer( mpAPosition, dataBuffer, OFFSET_VERTEX, COORDS_PER_VERTEX, STRIDE_VERTEX*6 ); // one vertex every 6
    }
    if ( visibilityBuffer != null ) {
      GL.setAttributePointer( mAVisible, visibilityBuffer, OFFSET_VISIBILITY, COORDS_PER_VISIBILITY, STRIDE_VISIBILITY_6 );
    }
    GL.setUniform( mpUPointSize, mPointSize );
    GL.setUniform( mpUColor, color[0], color[1], color[2], color[3] );
    GL.setUniformMatrix( mpUMVPMatrix, mvpMatrix );
  }

  private void bindDataPosHL( float[] mvpMatrix ) 
  {
    if ( dataBuffer != null ) {
      GL.setAttributePointer( mpAPositionHL, dataBuffer, OFFSET_VERTEX, COORDS_PER_VERTEX, STRIDE_VERTEX*6 ); // one vertex every 6
    }
    if ( visibilityBuffer != null ) {
      GL.setAttributePointer( mAVisible, visibilityBuffer, OFFSET_VISIBILITY, COORDS_PER_VISIBILITY, STRIDE_VISIBILITY_6 );
    }
    GL.setUniform( mpUPointSizeHL, mPointSize4 );
    // GL.setUniform( mpUColorHL, 1.0f, 0.0f, 0.0f, 1.0f );
    GL.setUniformVector( mpUColorHL, mHLcolor );
    GL.setUniformMatrix( mpUMVPMatrixHL, mvpMatrix );
  }

  // void unbindData() 
  // {
  //   GL.releaseAttribute( mAPosition );
  //   GL.releaseAttribute( mADelta );
  //   GL.releaseAttribute( mATexCoord );
  //   GLES20.glActiveTexture( 0 );
  // }

  // ---------------------------------------------------------------
  // FEEDBACK

  /** check if i can highlight a station 
   * @param idx       station index
   * @param highlight whether to mark the station highlight
   * @return fullname of highlighted station or null
   * @note this is used also to get a station name for measuring
   */ 
  private String checkName( int idx, boolean highlight )
  {
    // TDLog.v("GL check name: idx " + idx + " highlight " + highlight );
    if ( idx < 0 ) { 
      if ( highlight ) setHighlight( -1 );
      return null;
    }
    if ( visibilityBuffer == null || visibilityBuffer.get(6*idx) < 0.5f) {
      return null;
    }
    if ( highlight ) {
      setHighlight( idx );
    }
    GlName name = mNames.get( idx );
    return name.fullname;
  }

  /** check if a station in close to the point (x,y) on the display
   * @param x         canvas X coordinates
   * @param y         canvas Y coordinates
   * @param matrix    MVP matrix
   * @param dim       minimum distance
   * @param highlight whether to mark the station highlight
   * @return fullname of highlighted station or null
   */ 
  String checkName( float x, float y, float[] matrix, double dmin, boolean highlight )
  {
    if ( TDUtil.isEmpty(mNames) ) return null;
    dmin /= GlModel.mHalfWidth;
    // TDLog.v("dmin " + dmin + " width " + GlModel.mWidth );
    float[] w = new float[4];
    // StringBuilder sb = new StringBuilder();
    String name = null;
    int idx = -1;
    for ( int i=0; i<nameCount; ++ i ) {
      Matrix.multiplyMV( w, 0, matrix, 0, mData, 4*i ); // apply MVP matrix to i-th vector
      w[0] = w[0]/w[3] - x;
      w[1] = w[1]/w[3] - y;
      double d = (Math.abs(w[0]) + Math.abs(w[1]) );
      // sb.append( mNames[i] + " " + d );
      if ( d < dmin ) { dmin = d; idx = i; }
    }
    // TDLog.v("check name " + sb.toString() + " idx " + idx );
    return checkName( idx, highlight );
  }

  // zn, zf normalized (with w=1)
  // dmin distance in world space
  // String checkName( float[] zn, float[] zf, double dmin, boolean highlight )
  // {
  //   if ( TDUtil.isEmpty(mNames) ) return null;
  //   dmin = dmin * dmin;
  //   int idx = -1;
  //   final float[] dz = { zf[0] - zn[0], zf[1] - zn[1], zf[2] - zn[2] };
  //   double len2 = Vector3D.lengthSquare( dz, 0 );
  //   for ( int i=0; i<nameCount; ++ i ) {
  //     float[] v = { mData[4*i+0] - zn[0], mData[4*i+1] - zn[1], mData[4*i+2] - zn[2] };
  //     double cx = Vector3D.crossProductLengthSquare( dz, 0, v, 0 ) / len2;
  //     if ( cx < dmin ) {
  //       dmin = cx;
  //       idx  = i;
  //     }
  //   }
  //   return checkName( idx, highlight );
  // }

  // ------------------------------------------------------------------------------
  // dave Vector3D already in GL orientation (Y upward)
  // FIXME INCREMENTAL private void initBuffer( ArrayList< GlName > names )
  private void initBuffer( )
  {
    // TDLog.v( TAG + "init buffer " + nameCount );
    // ---------- BASE POINT
    float[] data6 = new float[ nameCount * 3 * NN ]; // 3 float, XYZ, per vertex
    for ( int i=0; i<nameCount; ++ i) {
      Vector3D vv = mNames.get( i ).pos;
      int off6 = 3 * NN * i;
      for (int j=0; j<NN; ++j ) {
        data6[ off6++ ] = (float)vv.x;
        data6[ off6++ ] = (float)vv.y;
        data6[ off6++ ] = (float)vv.z;
      }
    }
    dataBuffer = DataBuffer.getFloatBuffer( data6.length );
    if ( dataBuffer != null ) {
      // TDLog.v("NAMES put in data buffer " + data6.length );
      dataBuffer.put( data6 );
    }
    initTextureBuffer();
    initVisibilityBuffer();
  }

  private void initVisibilityBuffer()
  {
    // TDLog.v( TAG + "init visibility buffer");
    // if ( visibilityBuffer == null ) {
      visibilityBuffer = DataBuffer.getFloatBuffer( 6 * nameCount );
      for ( int i=0; i< 6 * nameCount; ++ i) {
        visibilityBuffer.put( i, 1.0f);
      }
    // }
  }

  // ------------------------------------------------------------------------------
  // dave Vector3D already in GL orientation (Y upward)
  private void initTextureBuffer( )
  {
    // TDLog.v("names texture buffer - count " + nameCount );
    // ---------- BASE POINT
    mData = new float[ nameCount * 4 ];
    for ( int i=0; i<nameCount; ++ i) {
      Vector3D vv = mNames.get( i ).pos;
      int off4 = 4 * i;
      mData[off4  ] = (float)vv.x; // save data vectors for the check
      mData[off4+1] = (float)vv.y;
      mData[off4+2] = (float)vv.z;
      mData[off4+3] = 1;
    } // END INCREMENTAL

    // ---------- TEXT BITMAP
    // TDLog.v("Names init width " + GlModel.mWidth );
    float w1 = TEXT_SIZE / GlModel.mWidth;
    // TDLog.v("names " + nameCount + " w1 " + w1 );
    float[] pos = new float[ nameCount * 4 * NN ]; // Dx, Dy, Dz=0, S, T
    boolean done = false;
    int DIMX = 128;
    int DIMY = 128;
    Paint textPaint = new Paint(); // text paint
    textPaint.setTextSize(24);
    textPaint.setAntiAlias(true);
    textPaint.setColor( 0xffff00ff ); // pink
    Bitmap bitmap0 = null;
    while ( ! done ) {
      DIMX *= 2;
      DIMY *= 2;
      // TDLog.v("DIM " + DIMX + " names " + nameCount );
      bitmap0 = Bitmap.createBitmap( DIMX, DIMY, Bitmap.Config.ARGB_8888); // Create an empty, mutable bitmap, 4-Byte/pixel
              // could use ALPHA_8: 1-Byte/pixel, and draw only alpha ?
      if ( bitmap0 == null ) {
        TDLog.e("NAMES null bitmap");
        break;
      }
      bitmap0.eraseColor(0);
      Canvas canvas = new Canvas(bitmap0); // get a canvas to paint over the bitmap
      if ( canvas == null ) { // always false
        TDLog.e("NAMES null canvas");
        bitmap0.recycle();
        bitmap0 = null;
        break;
      }
      canvas.drawColor( 0x00000000 ); // fill canvas transparent
      // ---------- TEXT COORDS
      int xoff = 0;
      int yoff = 0;
      int dymax = 0;
      Rect bounds = new Rect();

      float ds = 1.0f/DIMX;
      float dt = 1.0f/DIMY;
      float s = 0;
      float t = 0;
      int i = 0;
      for ( ; i<nameCount; ++i ) {
        String name = mNames.get(i).name;
        textPaint.getTextBounds( name, 0, name.length(), bounds );
        // TDLog.v("NAMES " + name + " bounds " + bounds.left + " " + bounds.top + " " + bounds.right + " " + bounds.bottom );
        int dx = bounds.right - bounds.left;
        if ( xoff+bounds.right >= DIMX ) {
          xoff  = 0;
          yoff += dymax;
          dymax = 0;
        }
        int dy = bounds.bottom - bounds.top;
        if ( dy > dymax ) dymax = dy;
        int y = yoff - bounds.top;
        if ( yoff + bounds.bottom >= DIMY ) {
          bitmap0.recycle();
          bitmap0 = null;
          break;
        }
        int x = xoff;
        xoff += bounds.right;
        canvas.drawText( name, x, y, textPaint); // draw the text centered
        // TDLog.v("NAMES " + name + " bounds " + bounds.left + " " + bounds.top + " " + bounds.right + " " + bounds.bottom + " X " + x + " Y " + y );

        float s1 = x*ds;
        float t2 = yoff * dt; // 1 - y*dt; // 1 - y*dt;
        float s2 = s1 + bounds.right * ds;
        float t1 = y * dt; // t2 - dy * dt;

        float x2 = dx * w1;
        float y2 = dy * w1;
        // TDLog.v("NAMES " + name + " S " + s1 + " " + s2 + " T " + t1 + " " + t2 + " X2 " + x2 + " Y2 " + y2 );

        int off = i*4 * NN; // 6 points for each name; (X,Y,S,T): (X,Y) canvas position, (S,T) texture position; two triangles
                            // (-x2,-y2) -- (x2,-y2)      (s1,t1) -- (s2,t1)
                            //     |     \  B   |            |    \     |
                            //     |   A  \     |    =>      |     \    |
                            // (-x2, y2) -- (x2, y2)      (s1,t2) -- (s2,t2)
        pos[off  ] =-x2; pos[off+1] =-y2; pos[off+2] = s1; pos[off+3] = t1; off += 4;
        pos[off  ] =-x2; pos[off+1] = y2; pos[off+2] = s1; pos[off+3] = t2; off += 4;
        pos[off  ] = x2; pos[off+1] = y2; pos[off+2] = s2; pos[off+3] = t2; off += 4;
        
        pos[off  ] =-x2; pos[off+1] =-y2; pos[off+2] = s1; pos[off+3] = t1; off += 4;
        pos[off  ] = x2; pos[off+1] = y2; pos[off+2] = s2; pos[off+3] = t2; off += 4;
        pos[off  ] = x2; pos[off+1] =-y2; pos[off+2] = s2; pos[off+3] = t1; off += 4;
      }
      // TDLog.v("I " + i + " count " + nameCount );
      done = ( i == nameCount );
    }
    if ( bitmap0 == null ) {
      nameBuffer  = null;
    } else {
      // TDLog.v("names create name buffer " + pos.length );
      nameBuffer = DataBuffer.getFloatBuffer( nameCount * 4 * NN );
      if ( nameBuffer != null ) {
        nameBuffer.put( pos, 0, nameCount * 4 * NN );
      }
    }
    mBitmap = bitmap0;
    if ( mBitmap == null ) {
      TDLog.e( TAG + "bitmap is null");
    }
    unbindTexture(); // FIXME TODO ?
  }

  // --------------------------------------------------------------------
  // UTILITIES

  /** @return the number of names
   */
  public int size() { return nameCount; }

  private void releaseBitmap()
  {
    if ( mBitmap != null ) {
      mBitmap.recycle();
      mBitmap = null;
    }
  }

  synchronized void release()
  {
    if ( mTexId > 0 ) TopoGL.trashTexture( mTexId );
    forgetTexture();
    releaseBitmap();
  }

  void forgetTexture() { mTexId = -1; }

  // --------------------------------------------------------------------
  // OpenGL

  private static int mProgram;
  private static int mProgramHL;
  private static int mProgramPos;
  private static int mProgramPosHL;

  private static int mUMVPMatrix;
  private static int mAPosition;
  private static int mAVisible;
  private static int mADelta;
  private static int mUTextSize;
  private static int mATexCoord;
  private static int mUTexUnit;
  // private static int mUScaleMatrix;

  private static int mpUMVPMatrix;
  private static int mpAPosition;
  private static int mpUPointSize;
  private static int mpUColor;

  // the red highlight box has only the delta-XY and the textSize
  private static int mUMVPMatrixHL;
  private static int mAPositionHL;
  private static int mADeltaHL;
  private static int mUTextSizeHL;
  private static int mUColorHL;

  // the point red highlight has only the pointSize
  private static int mpUMVPMatrixHL;
  private static int mpAPositionHL;
  private static int mpUPointSizeHL;
  private static int mpUColorHL;

  static void initGL( Context ctx ) 
  {
    if ( ! mNamesVisible && TDandroid.ABOVE_API_28 ) {
      mProgram = GL.makeProgram( ctx, R.raw.name_vertex, R.raw.name_fragment );
      mProgramPos = GL.makeProgram( ctx, R.raw.name_pos_vertex, R.raw.name_pos_fragment );
      mProgramHL  = GL.makeProgram( ctx, R.raw.name_hl_vertex, R.raw.name_hl_fragment );
      mProgramPosHL  = GL.makeProgram( ctx, R.raw.name_pos_hl_vertex, R.raw.name_pos_hl_fragment );
    } else {
      mProgram = GL.makeProgram( ctx, R.raw.name_vertex_eight, R.raw.name_fragment_eight );
      mProgramPos = GL.makeProgram( ctx, R.raw.name_pos_vertex, R.raw.name_pos_fragment );
      mProgramHL  = GL.makeProgram( ctx, R.raw.name_hl_vertex_eight, R.raw.name_hl_fragment_eight );
      mProgramPosHL  = GL.makeProgram( ctx, R.raw.name_pos_hl_vertex, R.raw.name_pos_hl_fragment );
    }
    setLocations( mProgram );
    setLocationsPos( mProgramPos );
    setLocationsHL( mProgramHL );
    // mProgramPosHL  = GL.makeProgram( ctx, R.raw.name_pos_hl_vertex, R.raw.name_pos_hl_fragment, R.raw.name_pos_hl_geometry );
    setLocationsPosHL( mProgramPosHL );
  }

  private static void setLocationsPos( int program ) 
  {
    mpAPosition  = GL.getAttribute( program, GL.aPosition );
    mpUPointSize = GL.getUniform(   program, GL.uPointSize );
    mAVisible    = GL.getAttribute( program, GL.aVisible );
    mpUColor     = GL.getUniform(   program, GL.uColor );
    mpUMVPMatrix = GL.getUniform(   program, GL.uMVPMatrix );
  }

  private static void setLocations( int program ) 
  {
    mAPosition  = GL.getAttribute( program, GL.aPosition );
    mADelta     = GL.getAttribute( program, GL.aDelta );
    if ( ! mNamesVisible && TDandroid.ABOVE_API_28 ) {
      mAVisible   = GL.getAttribute( program, GL.aVisible );
    }
    mATexCoord  = GL.getAttribute( program, GL.aTexCoord );
    mUTextSize  = GL.getUniform(   program, GL.uTextSize );
    mUTexUnit   = GL.getUniform(   program, GL.uTexUnit );
    mUMVPMatrix = GL.getUniform(   program, GL.uMVPMatrix );
    // mUScaleMatrix = GL.getUniform( program, "uScaleMatrix" );
  }
  private static void setLocationsPosHL( int program ) 
  {
    mpAPositionHL  = GL.getAttribute( program, GL.aPosition );
    mpUPointSizeHL = GL.getUniform(   program, GL.uPointSize );
    mAVisible      = GL.getAttribute( program, GL.aVisible );
    mpUColorHL     = GL.getUniform(   program, GL.uColor );
    mpUMVPMatrixHL = GL.getUniform(   program, GL.uMVPMatrix );
  }


  private static void setLocationsHL( int program ) 
  {
    mAPositionHL  = GL.getAttribute( program, GL.aPosition );
    mADeltaHL     = GL.getAttribute( program, GL.aDelta );
    if ( ! mNamesVisible && TDandroid.ABOVE_API_28 ) {
      mAVisible     = GL.getAttribute( program, GL.aVisible );
    }
    mUTextSizeHL  = GL.getUniform(   program, GL.uTextSize );
    mUColorHL     = GL.getUniform(   program, GL.uColor );
    mUMVPMatrixHL = GL.getUniform(   program, GL.uMVPMatrix );
  }
}


