/* @file DrawingSurface.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief TopoDroid drawing: drawing surface (canvas)
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDFile;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.num.NumStation;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.PlotType;

import android.content.Context;

import android.app.Activity;
// import android.os.Handler;
// import android.os.Message;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
// import android.view.View;

// import android.view.MotionEvent;

import android.graphics.Canvas;
// import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.PointF;
import android.graphics.PorterDuff;

import java.util.ArrayList;
// import java.util.TreeSet;
// import java.util.Collections;
// import java.util.Iterator;
import java.util.List;
import java.util.HashMap;

import java.io.PrintWriter;
import java.io.FileInputStream;
import java.io.DataInputStream;

import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 */
public class DrawingSurface extends SurfaceView // TH2EDIT was package
                            implements SurfaceHolder.Callback
                            , IDrawingSurface
{
  static final int DRAWING_PLAN     = 1;
  static final int DRAWING_PROFILE  = 2;
  static final int DRAWING_SECTION  = 3;
  static final int DRAWING_OVERVIEW = 4;

  protected DrawThread mDrawThread;

  private boolean mSurfaceCreated = false;
  private volatile boolean isDrawing = true;

  private DrawingPath mPreviewPath;
  // private SurfaceHolder mHolder; // canvas holder
  // private final Context mContext;
  // private AttributeSet mAttrs;
  private IZoomer mZoomer = null;
  private int mWidth;            // canvas width
  private int mHeight;           // canvas height
  private long mType; 

  private DrawingLabelPath mLabelPath;

  static private DrawingCommandManager commandManager = null; 

  static private DrawingCommandManager mCommandManager1 = null;
  static private DrawingCommandManager mCommandManager2 = null;
  static private DrawingCommandManager mCommandManager3 = null;

  private DrawingStationSplay mStationSplay; // splays on/off at stations


  /** @return true if the surface has a commang-manager
   */
  boolean hasCommandManager() { return commandManager != null; }

  void setLabelPath( DrawingLabelPath path ) // SR
  {
    mLabelPath = path;
    // TDLog.v("LABEL setLabelPath: " + (path != null));
    if ( path != null ) {
      setFocusableInTouchMode( true );
      setFocusable( true );
      requestFocus();
      // TDLog.v("LABEL hasFocus: " + hasFocus());
    } else {
      clearFocus();
    }
  }

  @Override
  public boolean onCheckIsTextEditor() // SR
  {
    // TDLog.v("LABEL onCheckIsTextEditor: " + (mLabelPath != null));
    return mLabelPath != null;
  }

  @Override
  public InputConnection onCreateInputConnection( EditorInfo outAttrs ) // SR
  {
    // TDLog.v("LABEL onCreateInputConnection: " + (mLabelPath != null));
    if ( mLabelPath == null ) return null;
    outAttrs.inputType = android.text.InputType.TYPE_CLASS_TEXT
                       | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    outAttrs.imeOptions = EditorInfo.IME_ACTION_NONE;

    return new BaseInputConnection( this, false )
    {
      @Override
      public boolean commitText( CharSequence text, int newCursorPosition )
      {
        // TDLog.v("LABEL commitText [" + text + "]");
        if ( mLabelPath != null && text != null ) {
          for ( int i = 0; i < text.length(); ++i ) {
            mLabelPath.addTextChar( Character.toChars( text.charAt(i) ) );
          }
        }
        return true;
      }

      @Override
      public boolean deleteSurroundingText( int beforeLength, int afterLength )
      {
        // TDLog.v("LABEL deleteSurroundingText " + beforeLength + " " + afterLength);
        if ( mLabelPath != null && beforeLength > 0 ) {
          for ( int i = 0; i < beforeLength; ++i ) {
            mLabelPath.delTextChar();
          }
        }
        return true;
      }
    };
  }
  // -----------------------------------------------------
  // SCRAPS 

  /** get the current scrap index
   */
  int scrapIndex() { return ( commandManager == null )? 0 : commandManager.scrapIndex(); }

  // /** get the maximum scrap index
  //  */
  // int scrapMaxIndex() { return ( commandManager == null )? 0 : commandManager.scrapMaxIndex(); }

  /** get the number of scraps
   */
  int scrapNumber() { return ( commandManager == null )? -1 : commandManager.scrapNumber(); }

  /** get the number (index in the list) of the current scrap
   */
  int currentScrapNumber() { return ( commandManager == null )? -1 : commandManager.currentScrapNumber(); }

  /** get a new scrap index 
   * @param force   whether to do also for command-3 // TH2EDIT no force param
   */
  public int newScrapIndex( boolean force )   { return ( commandManager == null )? 0 : commandManager.newScrapIndex( force ); }

  /** toggle the scrap index
   * @param force   whether to do also for command-3 // TH2EDIT no force param
   * @param k       advance step
   */
  int toggleScrapIndex( boolean force, int k ) { return ( commandManager == null )? 0 : commandManager.toggleScrapIndex( force, k ); }

  /** delete the current scrap
   * @param force   whether to do also for command-3 // TH2EDIT no force param
   */
  void deleteCurrentScrap( boolean force ) 
  { 
    if ( commandManager == null ) return;
    if ( ( ! force ) && commandManager == mCommandManager3 ) return;
    commandManager.deleteCurrentScrap( force );
  }

  // TH2EDIT
  public boolean setScrapOptions( int idx, String options )
  {
    return commandManager != null && commandManager.setScrapOptions(idx, options);
  }

  // -----------------------------------------------------
  // MANAGER CACHE
  static private HashMap<String, DrawingCommandManager> mCache = new HashMap<String, DrawingCommandManager>();

  /** clear the cache of managers
   * @note the cache is cleared when the survey is renamed
   */
  static void clearManagersCache()
  {
    mCache.clear();
    // TDLog.Log( TDLog.LOG_IO, "clear managers cache");
  }

  // static void dumpCacheKeys()
  // {
  //   for ( String key : mCache.keySet() ) TDLog.Log( TDLog.LOG_IO, "Key: " + key );
  // }

  /** add a manager to the cache
   * @param fullname    fullname of the plot (of the manager)
   */
  private static void addManagerToCache( String fullname ) 
  { 
    if ( TDSetting.mPlotCache && commandManager != null ) {
      // if ( mCache.get( fullname ) != null ) {
      //   TDLog.Log( TDLog.LOG_IO, "replace manager into cache " + fullname );
      // } else {
      //   TDLog.Log( TDLog.LOG_IO, "add manager to cache " + fullname );
      // }
      mCache.put( fullname, commandManager );
      // if ( TDLog.LOG_IO ) dumpCacheKeys();
    }
  }

  /** reset a manager
   * @param mode        command-manager mode (plot type)
   * @param fullname    ...
   * @param is_extended whether it is an extended profile
   * @return true if saved manager can be used
   */
  boolean resetManager( int mode, String fullname, boolean is_extended )
  {
    boolean ret = false;
    DrawingCommandManager manager = null;

    // TDLog.v( "cache size " + mCache.size() );

    if ( mode == DRAWING_PLAN ) {
      if ( TDSetting.mPlotCache && fullname != null ) manager = mCache.get( fullname );
      // TDLog.Log( TDLog.LOG_IO, "check out PLAN from cache " + fullname + " found: " + (manager!=null) );
      if ( manager == null ) {
        mCommandManager1 = new DrawingCommandManager( DRAWING_PLAN, fullname );
      } else {
        mCommandManager1 = manager;
        mCommandManager1.setDisplayPoints( false );
        ret = true;
      }
      commandManager = mCommandManager1;
    } else if ( mode == DRAWING_PROFILE ) {
      if ( TDSetting.mPlotCache && fullname != null ) manager = mCache.get( fullname );
      // TDLog.Log( TDLog.LOG_IO, "check out PROFILE from cache " + fullname + " found: " + (manager!=null) );
      if ( manager == null ) {
        mCommandManager2 = new DrawingCommandManager( DRAWING_PROFILE, fullname );
	if ( is_extended ) mCommandManager2.mIsExtended = true;
      } else {
        mCommandManager2 = manager;
        mCommandManager2.setDisplayPoints( false );
        ret = true;
      }
      commandManager = mCommandManager2;
    } else {
      if ( mCommandManager3 == null ) {
        mCommandManager3 = new DrawingCommandManager( mode, fullname );
      } else {
        mCommandManager3.clearDrawing( false );
      }
      commandManager = mCommandManager3;
    }
    return ret;
  }

  // -----------------------------------------------------

  /** set the mode of selection
   * @param mode   selection mode
   */
  void setSelectMode( int mode )
  { 
    if ( commandManager != null ) commandManager.setSelectMode( mode );
  }

  /** set the manager
   * @param mode    manager mode
   * @param type    plot type
   */
  void setManager( int mode, int type )
  {
    mType = type;
    // TDLog.v( " set manager type " + type );
    // commandManager = null; // FIXME_WHICH
    if ( mode == DRAWING_PROFILE ) {
      if ( mCommandManager2 != null ) commandManager = mCommandManager2;
    } else if ( mode == DRAWING_PLAN ) {
      if ( mCommandManager1 != null ) commandManager = mCommandManager1;
    } else {
      commandManager = mCommandManager3;
    }
  }

  /** start to create the reference of a manager (and set the manager)
   * @param mode    manager mode
   * @param type    plot type
   */
  void newReferences( int mode, int type )
  {
    setManager( mode, type );
    commandManager.newReferences();
  }

  /** commit the reference
   */
  void commitReferences()
  {
    commandManager.commitReferences();
  }


  // -----------------------------------------------------

  /** @return the canvas width
   */
  public int width()  { return mWidth; }

  // /** @return the canvas height - UNUSED
  //  */
  // public int height() { return mHeight; }

  /** @return the sketch drawing scale
   */
  float getScale() { return (commandManager == null) ? 1.0f  : commandManager.getScale(); }

  // /** test if the surface is selectable - UNUSED
  //  * @return true if the surface items are selectable
  //  */
  // boolean isSelectable() { return commandManager != null && commandManager.isSelectable(); }

  /** set the zoomer
   * @param zoomer   zoomer
   */
  void setZoomer( IZoomer zoomer ) { mZoomer = zoomer; }

  /** cstr
   * @param context context
   * @param attrs   attributes
   */
  public DrawingSurface(Context context, AttributeSet attrs) 
  {
    super(context, attrs);
    mWidth = 0;
    mHeight = 0;

    mDrawThread = null;
    // mContext = context;
    // mAttrs   = attrs;
    // mHolder = getHolder();
    // mHolder.addCallback(this);
    getHolder().addCallback(this);
    // mCommandManager1 = new DrawingCommandManager();
    // mCommandManager2 = new DrawingCommandManager();
    commandManager = mCommandManager3;
    mStationSplay  = new DrawingStationSplay();
  }

  // -------------------------------------------------------------------

  /** set whether to display points, in the current manager
   * @param display  whether to display the points
   */
  void setDisplayPoints( boolean display ) 
  { 
    commandManager.setDisplayPoints( display );
    if ( display ) {
    } else {
      commandManager.syncClearSelected();
    }
  }

  /** get the index for the next area item, in the current manager
   * @return index for the next area item
   */
  int getNextAreaIndex() { return commandManager.getNextAreaIndex(); }

  // void setScaleBar( float x0, float y0 ) 
  // { 
  //   commandManager.setScaleBar(x0,y0);
  // }
  
  /** get the shots that intersect a line portion, in the current manager
   * @param p1 first point of the line portion
   * @param p2 second point of the line portion
   * @return the list of shots that intersects the segment (p1--p2)
   */
  List< DrawingPathIntersection > getIntersectionShot( LinePoint p1, LinePoint p2 )
  {
    return commandManager.getIntersectionShot(p1, p2);
  }

  /* FIXME_HIGHLIGHT
  void highlights( TopoDroidApp app ) { 
    // TDLog.v( "surface [3] highlight: nr. " + app.getHighlightedSize() );
    if ( mCommandManager2 != null ) {
      if ( mCommandManager1 != null ) mCommandManager1.highlights( app );
      if ( mCommandManager2 != null ) mCommandManager2.highlights( app );
    }
  }
  */

  // -----------------------------------------------------------

  /** set the global display mode
   * @param mode   display mode
   */
  static void setDisplayMode( int mode ) 
  { 
    // TDLog.v("Display Mode set " + String.format( "%d: %x", k, mode ) );
    DrawingCommandManager.setDisplayMode(mode);
  }

  /** get the global display mode
   * @return the global display mode
   */
  static int getDisplayMode( ) { return DrawingCommandManager.getDisplayMode(); }

  /** if stations are displayed toggle between names and elevations
   */
  void  toggleStationsRefs() { DrawingCommandManager.toggleStationsRefs(); }

  /** set the transform in the current manager
   * @param act    activity
   * @param dx     X shift
   * @param dy     Y shift
   * @param s      scale
   * @param landscape whether landscape-presentation
   * 
   * the transformation is
   *  X -> (x+dx)*s = x*s + dx*s
   *  Y -> (y+dy)*s = y*s + dy*s
   */
  public void setTransform( Activity act, float dx, float dy, float s, boolean landscape )
  {
    if ( commandManager != null ) // test for Xiaomi redmi note
      commandManager.setTransform( act, dx, dy, s, landscape );
  }

  /** split a line at a point, in the current manager
   * @param line   line
   * @param lp     line point where to split
   */
  void splitLine( DrawingLinePath line, LinePoint lp ) { commandManager.splitLine( line, lp ); }

  /** remove a line point, in the current manager
   * @param line   line
   * @param point  line point
   * @param sp     selection point
   * @return true if the point was removed
   */
  boolean removeLinePoint( DrawingPointLinePath line, LinePoint point, SelectionPoint sp ) 
  { return commandManager.removeLinePoint(line, point, sp); }

  /** remove a line point from the selection, in the current manager
   * @param line   line
   * @param point  line point
   * @return true if the point was removed
   */
  boolean removeLinePointFromSelection( DrawingLinePath line, LinePoint point ) 
  { return commandManager.removeLinePointFromSelection( line, point ); }

  /** remove a splay path, in the plan and profile manager
   * @param p   splay path
   * @param sp  selection point for the path p
   *
   * @note this must be called only by plan or profile
   */
  void deleteSplay( DrawingSplayPath p, SelectionPoint sp )
  {
    if ( mCommandManager1 != null ) mCommandManager1.deleteSplay( p, sp );
    if ( mCommandManager2 != null ) mCommandManager2.deleteSplay( p, sp );
  }

  /** remove a path, from the current manager
   * @param path   path to remove
   */
  void deletePath( DrawingPath path ) 
  { 
    isDrawing = true;
    EraseCommand cmd = new EraseCommand();
    commandManager.deletePath( path, cmd );
    commandManager.addEraseCommand( cmd );
  }

  // PATH_MULTISELECTION
  /** @return true if a multiselection is going on
   */ 
  boolean isMultiselection()  { return commandManager.isMultiselection(); }

  /** @return the multiselection type (-1 none)
   */
  int getMultiselectionType() { return commandManager.getMultiselectionType(); }

  /** start the multiselection
   */
  void startMultiselection()  { commandManager.startMultiselection(); }

  /** clear the multiselection
   */
  void resetMultiselection() { commandManager.resetMultiselection(); }

  /** store the current multiselection
   */
  void storeMultiselection() { commandManager.storeMultiselection(); }

  /** join the lines in the current multiselection
   * @param dcim     maximum gap for join
   */
  void joinMultiselection( float dmin ) { commandManager.joinMultiselection( dmin ); }

  /** delete the items in the current multiselection
   */
  void deleteMultiselection() { commandManager.deleteMultiselection(); }

  /** decimate the lines in the current multiselection
   */
  void decimateMultiselection() { commandManager.decimateMultiselection(); }

  /** restore the stored multiselection
   */
  void restoreMultiselection() { commandManager.restoreMultiselection(); }

  /** @return true if there is a stored multiselection
   */
  boolean hasStoredMultiselection() { return commandManager.hasStoredMultiselection(); }
  // end PATH_MULTISELECTION

  /** sharpen a line, in the current manager
   * @param line   line
   */
  void sharpenPointLine( DrawingPointLinePath line ) { commandManager.sharpenPointLine( line ); }

  /** decimate a line, in the current manager
   * @param line   line
   * @param decimation   log-decimation 
   */
  void reducePointLine( DrawingPointLinePath line, int decimation ) { commandManager.reducePointLine( line, decimation ); }

  /** make a line rock-like, in the current manager
   * @param line   line
   * @note called by drawing window, forward to comman manager
   */
  void rockPointLine( DrawingPointLinePath line ) { commandManager.rockPointLine( line ); }

  /** close a line, in the current manager
   * @param line   line
   */
  void closePointLine( DrawingPointLinePath line ) { commandManager.closePointLine( line ); }

  /** make the line a straight segment
   * @param line   line
   */
  void straightPointLine( DrawingPointLinePath line ) { commandManager.straightPointLine( line ); }

  /** finish an erase command, in the current manager
   */
  void endEraser() { commandManager.endEraser(); }

  /** set the eraser circle, in the current manager
   * @param x    X canvas coords
   * @param y    Y canvas coords
   * @param r    circle radius
   */
  void setEraser( float x, float y, float r ) { commandManager.setEraser(x, y, r); } // canvas x,y, r

  /** erase at a position, in the current manager
   * @param x    X scene coords
   * @param y    Y scene coords
   * @param zoom current zoom (the larger the zoom, the bigger the sketch on the display)
   * @param cmd  erase command
   * @param erase_mode  erasing mode
   * @param erase_size  eraser size
   */
  void eraseAt( float x, float y, float zoom, EraseCommand cmd, int erase_mode, float erase_size ) 
  { commandManager.eraseAt( x, y, zoom, cmd, erase_mode, erase_size ); }
  
  /** add an erase command in the current manager
   * @param cmd   erase command
   */
  void addEraseCommand( EraseCommand cmd )
  {
    isDrawing = true;
    commandManager.addEraseCommand( cmd );
  }

  /**
   * @param mode   drawing mode 
   * @param type   plot type ( unused )
   * @param decl   declination [degrees]
   */
  void addScaleRef( int mode, int type, float decl )
  {
    switch ( mode ) {
      case DRAWING_PLAN: 
        if ( mCommandManager1 != null ) mCommandManager1.addScaleRef( decl ); // true ); // true = with extendAzimuth
        break;
      case DRAWING_PROFILE:
        if ( mCommandManager2 != null ) mCommandManager2.addScaleRef( decl );
        break;
      default:
        if ( mCommandManager3 != null ) mCommandManager3.addScaleRef( decl );
    }
  }

  /** clear shots and stations - only extended profile
   * @param type   plot type
   */
  void clearShotsAndStations( int type ) 
  {
    if ( PlotType.isExtended( type ) && mCommandManager2 != null ) {
      mCommandManager2.clearShotsAndStations();
    }
  }

  /** clear shots and stations - both plan and profile
   */
  void clearShotsAndStations( )
  {
    if ( mCommandManager1 != null ) mCommandManager1.clearShotsAndStations();
    if ( mCommandManager2 != null ) mCommandManager2.clearShotsAndStations();
  }

  // /** clear the reference - UNUSED
  //  * @param type   plot type
  //  */
  // void clearReferences( int type ) 
  // {
  //   if ( PlotType.isProfile( type ) ) {
  //     if ( mCommandManager2 != null ) mCommandManager2.clearReferences();
  //   } else if ( type == PlotType.PLOT_PLAN ) {
  //     if ( mCommandManager1 != null ) mCommandManager1.clearReferences();
  //   } else {
  //     mCommandManager3.clearReferences();
  //   }
  // }

  /** flip the profile - only profile manager
   * @param scrap  whether ti flip only the current scrap
   */
  void flipProfile( boolean scrap )
  {
    if ( mCommandManager2 != null ) mCommandManager2.flipXAxis( scrap );
  }

  // static Handler previewDoneHandler = new Handler()
  // {
  //   @Override
  //   public void handleMessage(Message msg) {
  //     isDrawing = false;
  //   }
  // };

  // synchronized void clearPreviewPath() { mPreviewPath = null; }

  /** reset the preview path: if null create an empty path
   * @note also called by DrawingWindow on split
   */
  synchronized void resetPreviewPath() { if ( mPreviewPath != null ) mPreviewPath.mPath = new Path(); }

  /** create the preview path
   * @param type   path type
   * @param paint  path paint
   */
  synchronized void makePreviewPath( int type, Paint paint ) // type = kind of the path
  {
    mPreviewPath = new DrawingPath( type, null, -1 );
    mPreviewPath.mPath = new Path();
    mPreviewPath.setPathPaint( paint );
  }

  /** get the preview path
   * @return the preview path, or null
   */
  Path getPreviewPath() { return (mPreviewPath != null)? mPreviewPath.mPath : null; }

  // ------------------ IDrawingSurface -----------------------

  /** draw a canvas - for screenshot 
   * @param canvas canvas
   * @return true on success
   */
  boolean drawCanvas( Canvas canvas )
  {
    try {
      canvas.drawColor(0, PorterDuff.Mode.CLEAR);
      commandManager.executeAll( canvas, mZoomer.zoom(), mStationSplay, false ); // false = no inverted_color
      return true;
    } catch ( Throwable e ) {
      e.printStackTrace();
    }
    return false;
  }
      

  /** refresh the surface
   * @param holder   surface holder
   */
  public void refresh( SurfaceHolder holder )
  {
    // if ( mZoomer != null ) mZoomer.checkZoomBtnsCtrl();
    Canvas canvas = null;
    try {
      canvas = holder.lockCanvas();
      // canvas.drawColor(0, PorterDuff.Mode.CLEAR);
      if ( canvas != null && commandManager != null ) {
        mWidth  = canvas.getWidth();
        mHeight = canvas.getHeight();
        canvas.drawColor(0, PorterDuff.Mode.CLEAR);
        commandManager.executeAll( canvas, mZoomer.zoom(), mStationSplay, false ); // false = no inverted_color
        // commandManager.executeAll( canvas, mZoomer.zoom(), mStationSplay ); 
        if ( mPreviewPath != null ) mPreviewPath.draw(canvas, null);
      }
    } finally {
      if ( canvas != null ) {
        holder.unlockCanvasAndPost( canvas ); // FIXME IllegalArgumentException ???
      }
    }
    TDUtil.yieldDown( 20 );
  }

  /** check if the surface is drawing
   * @return true if the surface is drawing
   */
  public boolean isDrawing() { return isDrawing; }

  /** set the boolean isDrawing
   * @param drawing   new value
   */
  public void setDrawing( boolean drawing ) { isDrawing = drawing; }

  // ----------------------------------------------------------

  /** split the drawing, in the current manager
   * @param border    splitting border
   * @param remove    whether to remove split items
   * @return the list of (a copy of the) split items
   */
  List< DrawingPath > splitPaths( ArrayList< PointF > border, boolean remove )
  {
    return commandManager.splitPaths( border, remove );
  }

  // TH2EDIT this method was commented
  /** clear the drawing (only for mSkipSaving)
   */
  void clearDrawing( boolean media ) { 
    assert( commandManager == mCommandManager3 );
    commandManager.clearDrawing( media ); 
  }

  /** set the paint of a station-name
   * @param st      station-name item
   * @param saved   list of saved stations
   * @param manager drawing command manager
   * @note used to return true if the station is the current active
   */
  private void setStationPaint( DrawingStationName st, List< StationInfo > saved, DrawingCommandManager manager, boolean plan )
  {
    if ( st == null ) return; // 20191010 should not be necessary: crash called from setCurrentStation
    String name = st.getName();
    NumStation num_st = st.getNumStation();

    if ( StationName.isCurrentStationName( name ) ) {
      if ( manager != null ) {
        // TDLog.v("Current station is " + name + " GREEN" );
        manager.setCurrentStationName( st );
      }
      st.setPathPaint( BrushManager.fixedStationActivePaint );
    } else if ( num_st.isHidden( plan ) ) {
      st.setPathPaint( BrushManager.fixedStationHiddenPaint );
    } else if ( num_st.canBarrier( plan ) ) {
      st.setPathPaint( BrushManager.fixedStationBarrierPaint );
    } else {
      st.setPathPaint( BrushManager.fixedStationPaint );
      if ( TDSetting.mSavedStations && saved != null ) { // the test on mSavedStations is extra care
	for ( StationInfo sst : saved ) {
	  if ( sst.mName.equals( num_st.name ) ) {
            st.setPathPaint( BrushManager.fixedStationSavedPaint );
	    break;
	  }
	}
      }
    }
  }

  /** clear the current station - reset its paint
   */
  private void clearCurrentStation() 
  {
    // TDLog.v("DRAW SURFACE Clear current station name ");
    DrawingStationName st = null;
    if ( mCommandManager1 != null ) {
      st = mCommandManager1.getCurrentStationName();
      if ( st != null ) {
        // TDLog.v("Clear current station name Manager 1");
        setStationPaint( st, null, mCommandManager1, true );
        mCommandManager1.setCurrentStationName( null );
      }
    }
    if ( mCommandManager2 != null ) {
      st = mCommandManager2.getCurrentStationName();
      if ( st != null ) {
        // TDLog.v("Clear current station name Manager 1");
        setStationPaint( st, null, mCommandManager2, false );
        mCommandManager2.setCurrentStationName( null );
      }
    }
  }

  // /** @return true if the command manager has a current station
  //  */
  // boolean hasCurrentStation() { return commandManager.hasCurrentStation(); }

  /** set the current station
   * @param st      station-name item - can be null to clear the current station 
   * @param saved   list of saved stations
   */
  void setCurrentStation( DrawingStationName st, List< StationInfo > saved )
  {
    // TDLog.v("Set current station now " + ( (st == null)? "null" : st.getName() ) );
    DrawingStationName st0 = commandManager.getCurrentStationName();
    if ( st0 != null /* && st0 != st */ ) {
      // TDLog.v("Clear current station old " + st0.getName() );
      DrawingStationName st1 = null;
      if ( mCommandManager1 != null ) {
        st1 = mCommandManager1.getCurrentStationName();
        mCommandManager1.setCurrentStationName( null );
        setStationPaint( st1, saved, mCommandManager1, true );
      } 
      if ( mCommandManager2 != null ) {
        st1 = mCommandManager2.getCurrentStationName();
        mCommandManager2.setCurrentStationName( null );
        setStationPaint( st1, saved, mCommandManager2, false );
      }
      if ( st == st0 ) {
        // TDLog.v("Set current station - same as old " + st0.getName() );
        return;
      }
    } else {
      // TDLog.v("Current station null");
    }
    if ( st != null ) {
      // TDLog.v("Set current station new " + st.getName() );
      st0 = commandManager.getStation( st.getName() );
      st0.setPathPaint( BrushManager.fixedStationActivePaint );
      commandManager.setCurrentStationName( st0 ); // this only saves the current-station object
      // setStationPaint( st0, saved, commandManager, mType == PlotType.PLOT_PLAN );
      if ( commandManager == mCommandManager1 ) {
        if ( mCommandManager2 != null ) {
          st0 = mCommandManager2.getStation( st.getName() );
          if ( st0 != null ) st0.setPathPaint( BrushManager.fixedStationActivePaint );
          mCommandManager2.setCurrentStationName( st0 );
          // setStationPaint( st0, saved, mCommandManager2, false );
        }
      } else if ( commandManager == mCommandManager2 ) {
        if ( mCommandManager1 != null ) {
          st0 = mCommandManager1.getStation( st.getName() );
          if ( st0 != null ) st0.setPathPaint( BrushManager.fixedStationActivePaint );
          mCommandManager1.setCurrentStationName( st0 );
          // setStationPaint( st0, saved, mCommandManager1, true );
        }
      }
    }
  }

  /** add a station-name drawing item
   * @param parent     name of the parent plot
   * @param num_st     station
   * @param x          X coord (scene)
   * @param y          Y coord (scene)
   * @param selectable whether the station is selectable
   * @param xsections  list of survey xsections
   * @param saved      list of saved stations
   * @return the new station-name item
   * @note called by DrawingWindow::computeReference
   */
  public DrawingStationName addDrawingStationName ( String parent, NumStation num_st, float x, float y, boolean selectable, 
		                             List< PlotInfo > xsections, List< StationInfo > saved ) // TH2EDIT was package
  {
    // TDLog.v( "add Drawing Station Name [1] " + num_st.name + " " + x + " " + y );
    // FIXME STATION_XSECTION
    // DO as when loaded

    DrawingStationName st = new DrawingStationName( num_st, x, y, scrapIndex() );
    setStationPaint( st, saved, commandManager, mType == PlotType.PLOT_PLAN );

    if ( xsections != null && parent != null ) {
      for ( PlotInfo plot : xsections ) {
        if ( plot.start.equals( st.getName() ) ) {
          // if ( plot.isXSectionShared() || parent.equals(plot.getXSectionParent()) ) { 
            st.setXSection( plot.azimuth, plot.clino, mType );
          // }
          break;
        }
      }
    }
    commandManager.addTmpStation( st, selectable ); // NOTE make this always true if you want station selectable on all sections
    return st;
  }

  /** add a station-name drawing item
   * @param type       ???
   * @param num_st     station
   * @param x          X coord (scene)
   * @param y          Y coord (scene)
   * @param selectable whether the station is selectable
   * @return the new station-name item
   */
  DrawingStationName appendDrawingStationName ( long type, NumStation num_st, float x, float y, boolean selectable )
  {
    // TDLog.v( "append Drawing Station Name [3] " + num_st.name + " " + x + " " + y );
    boolean plan = ( type == PlotType.PLOT_PLAN );
    DrawingCommandManager cmd = plan ? mCommandManager1 : mCommandManager2;
    clearCurrentStation();
    DrawingStationName st = new DrawingStationName( num_st, x, y, scrapIndex() );
    if ( cmd != null ) {
      setStationPaint( st, null, cmd, plan );
      cmd.appendStation( st, selectable ); // NOTE make this always true if you want station selectable on all sections
    }
    return st;
  }

  /** add a station-name drawing item
   * @param name       station name
   * @param x          X coord (scene)
   * @param y          Y coord (scene)
   * @return the new station-name item
   * @note called by DrawingWindow (for SECTION)
   * @note not selectable
   */
  public DrawingStationName addDrawingStationName( String name, float x, float y ) // TH2EDIT was package
  {
    // TDLog.v( "add Drawing Station Name [2] " + name + " " + x + " " + y );
    // NOTE No station_XSection in X-Sections
    DrawingStationName st = new DrawingStationName( name, x, y, scrapIndex() );
    st.setPathPaint( BrushManager.fixedStationPaint );
    commandManager.addTmpStation( st, false ); // NOTE make this true for selectable station in all sections
    return st;
  }

  /** highlight a station name
   * @param name  name to highight, or null to clear
   */
  void highlightStation( String name ) { commandManager.highlightStation( name ); }

  /** reset the "fixed" paint
   * @param app   application
   * @param paint new paint
   */
  void resetFixedPaint( TopoDroidApp app, Paint paint )
  {
    if ( mCommandManager1 != null ) mCommandManager1.resetFixedPaint( app, false, paint );
    if ( mCommandManager2 != null ) mCommandManager2.resetFixedPaint( app, true,  paint ); 
  }

  /** set the zoom "fixed"
   * @param fixed_zoom  value if fixed-zoom (0 = non-fixed)
   */
  void setFixedZoom( int fixed_zoom ) { if ( commandManager != null ) commandManager.setFixedZoom( fixed_zoom ); }

  /** @return the value of current fixed-zoom (0 = non-fixed)
   */
  int getFixedZoom( ) { return ( commandManager != null )? commandManager.getFixedZoom(): 0; }

  /** @return true if the zoom of the current manager is fixed
   */
  boolean isFixedZoom() { return commandManager != null && commandManager.isFixedZoom(); }

  // UNUSED : only for X-Sections autowalls
  // List< DrawingSplayPath > getSplays() { return commandManager.getSplays(); }

  // called by DrawingActivity::addFixedLine
  void addFixedSplayPath( DrawingSplayPath path, boolean selectable )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.addTmpSplayPath( path, selectable );
  }

  void addFixedLegPath( DrawingPath path, boolean selectable )
  {
    if ( commandManager == null || path == null ) {
      TDLog.e("null command manager");
      return;
    }
    commandManager.addTmpLegPath( path, selectable );
  }

  void appendFixedSplayPath( int type, DrawingSplayPath path, boolean selectable )
  {
    DrawingCommandManager cmd = ( type == PlotType.PLOT_PLAN )? mCommandManager1 : mCommandManager2;
    if ( cmd != null ) cmd.appendSplayPath( path, selectable );
  }

  void appendFixedLegPath( int type, DrawingPath path, boolean selectable )
  {
    DrawingCommandManager cmd = ( type == PlotType.PLOT_PLAN )? mCommandManager1 : mCommandManager2;
    if ( cmd != null ) cmd.appendLegPath( path, selectable );
  }

  void dropLastSplayPath( int type )
  {
    DrawingCommandManager cmd = ( type == PlotType.PLOT_PLAN )? mCommandManager1 : mCommandManager2;
    if ( cmd != null ) cmd.dropLastSplayPath( );
  }

  /** set the north arrow line
   * @param path  new north line 
   * @note  used only by DrawingWindow for H-Section
   */
  public void setNorthPath( DrawingPath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.setNorthLine( path );
  }

  /** set the path for the first point of a measurement
   * @param path   path for the first point
   */
  public void setFirstReference( DrawingMeasureStartPath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.setFirstReference( path );
  }

  /** set the path for the second point of a measurement
   * @param path   path for the second point
   */
  public void setSecondReference( DrawingMeasureEndPath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.setSecondReference( path );
  }

  /** add the path for the second point of a measurement
   * @param x  X coord of the point added to the second reference
   * @param y  Y coord of the point added to the second reference
   */
  public void addSecondReference( float x, float y )
  {
    if ( commandManager == null ) return;
    commandManager.addSecondReference( x, y );
  }

  // k : grid type 1, 10, 100
  public void addGridPath( DrawingPath path, int k )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.addTmpGrid( path, k );
  }

  // DEBUG
  // public int getGrid1Size() { return commandManager.getGrid1().size(); }
  // public int getGrid10Size() { return commandManager.getGrid10().size(); }

  /** add a drawing item
   * @param path  drawing item
   */
  public void addDrawingPath (DrawingPath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.addCommand( path );
  }

  // public void addDrawingDotPath (DrawingPath path) { commandManager.addDotCommand(path); }
  public void addDrawingDotPath ( DrawingPath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.addDotCommand( path );
  }

  /** @return the list of section outlines shifted by (dx,dy)
   * @param dx  X shift
   * @param dy  Y shift
   */
  List<DrawingLinePath> getSectionOutline( float dx, float dy )
  {
    if ( mCommandManager3 == null ) return null;
    return mCommandManager3.getSectionOutline( dx, dy );
  }

  /** add a scrap outline 
   * @param path  scrap outline
   */
  public void addScrapOutlinePath( DrawingLinePath path )
  {
    if ( commandManager == null || path == null ) return;
    commandManager.addScrapOutlinePath( path );
  }

  /** add an outline path
   * @param path     outline path
   * @note called only by DrawingIO::doLoadOutlineDataStream
   */
  public void addXSectionOutlinePath( DrawingOutlinePath path )
  {
    // TDLog.v("Drawing Surface: add XSection outline to command Manager" );
    if ( commandManager == null || path == null ) return;
    // commandManager.addXSectionOutlinePath( path );  // FIX_XSECTION
  } 

  // return true if point has been deleted
  void deleteSectionPoint( String scrap_name )
  {
    if ( commandManager == null || scrap_name == null ) return;
    commandManager.deleteSectionPoint( scrap_name, null ); // null eraseCommand
  }
  
  // void setBounds( float x1, float x2, float y1, float y2 ) { commandManager.setBounds( x1, x2, y1, y2 ); }

  void redo()
  {
    isDrawing = true;
    commandManager.redo();
  }

  void undo()
  {
    isDrawing = true;
    commandManager.undo();
  }

  boolean hasMoreRedo() { return commandManager!= null && commandManager.hasMoreRedo(); }

  // UNUSED
  // boolean hasMoreUndo()
  // { return commandManager!= null && commandManager.hasMoreUndo(); }

  // public boolean hasStationName( String name ) { return commandManager.hasUserStation( name ); }

  DrawingStationUser getStationPath( String name )
  {
    if ( commandManager == null ) return null;
    return commandManager.getUserStation( name );
  }

  public void addDrawingStationUser( DrawingStationUser path )
  {
    if ( commandManager == null ) return;
    commandManager.addUserStation( path );
  }
 
  void removeDrawingStationUser( DrawingStationUser path )
  {
    if ( commandManager == null ) return;
    commandManager.removeUserStation( path );
  }

  RectF getBitmapBounds( float scale )
  { 
    if ( commandManager == null ) return null;
    return commandManager.getBitmapBounds( scale );
  }

  /** try to continue an area
   * @param ap   area path
   * @param lp1  first point
   * @param lp2  last point
   * @param type area type
   * @param zoom canvas zoom (the larger the zoom, the bigger the sketch on the display)
   * @param size ???
   * @return true if the area ap1 has been added to an area in the sketch
   */
  boolean getAreaToContinue( DrawingAreaPath ap, LinePoint lp1, LinePoint lp2,  int type, float zoom, float size ) 
  {
    return commandManager.getAreaToContinue( ap, lp1, lp2, type, zoom, size );
  }

  /** try to continue a line
   * @param lp   line path
   * @param lp1  first point
   * @param lp2  last point
   * @param type line type
   * @param zoom canvas zoom (the larger the zoom, the bigger the sketch on the display)
   * @param size ???
   * @return true if the line lp1 has been added to a line in the sketch
   */
  boolean getLineToContinue( DrawingLinePath lp, LinePoint lp1, LinePoint lp2,  int type, float zoom, float size ) 
  {
    return commandManager.getLineToContinue( lp, lp1, lp2, type, zoom, size );
  }

  /** get the line to continue
   * @param lp   point
   * @param type line type
   * @param zoom canvas zoom (the larger the zoom, the bigger the sketch on the display)
   * @param size ???
   * @return the line to continue or null
   */
  DrawingLinePath getLineToContinue( LinePoint lp, int type, float zoom, float size ) 
  {
    return commandManager.getLineToContinue( lp, type, zoom, size );
  }

  // @param zoom canvas zoom (the larger the zoom, the bigger the sketch on the display)
  boolean modifyLine( DrawingLinePath line, DrawingLinePath lp2, float zoom, float size )
  {
    return commandManager.modifyLine( line, lp2, zoom, size );
  }
 
  /** add the points of the first line to the second line
   */
  void addLineToLine( DrawingLinePath line, DrawingLinePath line0 ) { commandManager.addLineToLine( line, line0 ); }

  // ---------------------------------------------------------------------
  // SELECT - EDIT

  // public SelectionPoint getPointAt( float x, float y ) { return commandManager.getPointAt( x, y ); }
  // public SelectionPoint getLineAt( float x, float y ) { return commandManager.getLineAt( x, y ); }
  // public SelectionPoint getAreaAt( float x, float y ) { return commandManager.getAreaAt( x, y ); }
  // public SelectionPoint getShotAt( float x, float y ) { return commandManager.getShotAt( x, y ); }

  // UNUSED
  // x,y canvas coords
  // DrawingStationName getStationAt( float x, float y, float size ) { return commandManager.getStationAt( x, y, size ); }

  // UNUSED
  // DrawingStationName getStation( String name ) { return commandManager.getStation( name ); }

  SelectionSet getItemsAt( float x, float y, float zoom, int mode, float size ) 
  { 
    return commandManager.getItemsAt( x, y, zoom, mode, size, mStationSplay );
  }

  // add item to multiselection
  void addItemAt( float x, float y, float zoom, float size ) 
  { 
    commandManager.addItemAt( x, y, zoom, size );
  }

  // set line range at the hot-item
  // type = range type
  boolean setRangeAt( float x, float y, float zoom, int type, float size )
  {
    return commandManager.setRangeAt( x, y, zoom, type, size );
  }

  DrawingAudioPath getAudioPoint( long bid ) { return commandManager.getAudioPoint( bid ); }

  boolean moveHotItemToNearestPoint( float dmin ) { return commandManager.moveHotItemToNearestPoint( dmin ); }
  boolean appendHotItemToNearestLine() { return commandManager.appendHotItemToNearestLine(); }
  
  int snapHotItemToNearestLine() { return commandManager.snapHotItemToNearestLine(); }
  int snapHotItemToNearestSplays( float dthr ) { return commandManager.snapHotItemToNearestSplays( dthr, mStationSplay ); }

  void splitPointHotItem() { commandManager.splitPointHotItem(); }
  void insertPointsHotItem() { commandManager.insertPointsHotItem(); }
  
  SelectionPoint hotItem() { return commandManager.hotItem(); }

  boolean hasSelected() { return commandManager.hasSelected(); }

  // void shiftHotItem( float dx, float dy, float range ) { commandManager.shiftHotItem( dx, dy, range ); }
  void shiftHotItem( float dx, float dy ) { commandManager.shiftHotItem( dx, dy ); }

  /** rotate the hot item 
   * @param dy   amount of rotation [degrees]
   */
  void rotateHotItem( float dy ) { commandManager.rotateHotItem( dy ); }

  /** @return the next selected point
   */
  SelectionPoint nextHotItem() { return commandManager.nextHotItem(); }

  /** @return the previous selected point
   */
  SelectionPoint prevHotItem() { return commandManager.prevHotItem(); }

  /** clear the selection
   */
  void clearSelected() { commandManager.syncClearSelected(); }

  /** shift the drawing
   * @param x   X-shift
   * @param y   Y-shift
   * @param scrap whether to shift only the current scrap
   */
  void shiftDrawing( float x, float y, boolean scrap ) { commandManager.shiftDrawing( x, y, scrap ); }

  // /** scrap drawing by a factor
  //  * @param z  factor
  //  * @param scrap whether to scale only the current scrap
  //  */
  // void scaleDrawing( float z, boolean scrap ) { commandManager.scaleDrawing( z, scrap ); }

  void affineTransformDrawing( float a, float b, float c, float d, float e, float f, boolean scrap ) 
  { commandManager.affineTransformDrawing( a,b,c, d,e,f, scrap ); }

  // ---------------------------------------------------------------------

  public void surfaceChanged( SurfaceHolder holder, int format, int width,  int height) 
  {
    // TDLog.Log( TDLog.LOG_PLOT, "surfaceChanged " );
    // TODO Auto-generated method stub
    mDrawThread.setHolder( holder );
  }


  public void surfaceCreated( SurfaceHolder holder ) 
  {
    // TDLog.Log( TDLog.LOG_PLOT, "surfaceCreated " );
    if ( mDrawThread == null ) {
      mDrawThread = new DrawThread(this, holder);
    } else {
      mDrawThread.setHolder( holder );
    }
    // mDrawThread.setRunning(true); // not necessary: done by start
    mDrawThread.start();
    isDrawing = true;
    mSurfaceCreated = true;
  }

  public void surfaceDestroyed( SurfaceHolder holder ) 
  {
    mSurfaceCreated = false;
    // TDLog.Log( TDLog.LOG_PLOT, "surfaceDestroyed " );
    // mDrawThread.setHolder( null );
    mDrawThread.setRunning(false);
    boolean retry = true;
    while (retry) {
      try {
        mDrawThread.join();
        retry = false;
      } catch (InterruptedException e) {
        // we will try it again and again...
      }
    }
    mDrawThread = null;
  }

  // OverviewWindow uses CommandManager3
  DrawingCommandManager getManager( long type, boolean overview )
  {
    if ( PlotType.isProfile( type ) ) return mCommandManager2;
    if ( type == PlotType.PLOT_PLAN ) return mCommandManager1;
    return mCommandManager3;
  }

  // -------------------------------------------------------------------
  // LOAD

  // called by OverviewWindow
  // @pre th2 != null
  // boolean addloadTherion( String th2, float xdelta, float ydelta, SymbolsPalette missingSymbols )
  // {
  //   SymbolsPalette localPalette = BrushManager.preparePalette();
  //   if ( (TDFile.getTopoDroidFile(th2)).exists() ) {
  //     return DrawingIO.doLoadTherion( this, th2, xdelta, ydelta, missingSymbols, localPalette );
  //   }
  //   return false;
  // }

  // @note th21 can be null
  // boolean modeloadTherion( String th21, SymbolsPalette missingSymbols )
  // {
  //   SymbolsPalette localPalette = BrushManager.preparePalette();
  //   if ( missingSymbols != null ) missingSymbols.resetSymbolLists();
  //   return DrawingIO.doLoadTherion( this, th21, 0, 0, missingSymbols, localPalette );
  // }

  /** add a sketch loaded from file
   * @param tdr        tdr file pathname
   * @param xdelta     X shift
   * @param ydelta     Y shift
   * @param plotname   sketch name (null for merging)
   * @note called by OverviewWindow
   * @pre tdr != null
   */
  boolean addLoadDataStream( String tdr, float xdelta, float ydelta, /* SymbolsPalette missingSymbols, */ String plotname )
  {
    // TDLog.v("Surface add load " + plotname +  " TDR " + tdr );
    boolean ret = false;
    SymbolsPalette localPalette = BrushManager.preparePalette();
    if ( (TDFile.getTopoDroidFile(tdr)).exists() ) {
      // TDLog.v( "add file " + tdr + " loading ... " + plotname );
      ret = DrawingIO.doLoadDataStream( this, tdr, xdelta, ydelta, /* missingSymbols, */ localPalette, null, false, plotname );
    }
    if ( ret && plotname != null ) {
      if ( plotname.startsWith( TDInstance.survey ) ) {
        int len = TDInstance.survey.length() + 1;
        if ( len < plotname.length() ) {
          linkSections( plotname.substring( len ) );
        }
      } else {
        linkSections( plotname );
      }
    }
    return ret;
  }

  /** load a sketch from file 
   * @param tdr1           tdr file pathname
   * @param fullname       sketch fullname (= survey-plot)
   * @param link_sections  whether to link xsections to station names
   * @return true if the file ws loaded or if the file does not exists
   * @note called only by DrawingWindow
   */
  boolean modeloadDataStream( String tdr1, String fullname, boolean link_sections /*, SymbolsPalette missingSymbols */ )
  {
    // TDLog.v("Surface mode load " + fullname + " TDR " + tdr1 + " link-sections " + link_sections );
    SymbolsPalette localPalette = BrushManager.preparePalette();
    // FIXME-MISSING if ( missingSymbols != null ) missingSymbols.resetSymbolLists();
    if ( tdr1 == null ) return false;
    if ( ! (TDFile.getTopoDroidFile( tdr1 )).exists() ) {
      // TDLog.v( "file " + tdr1 + " does not exist:  make enabled list from config");
      BrushManager.makeEnabledListFromConfig();
      ItemDrawer.resetRecentSymbols();
      return true;
    }
    // TDLog.v( "file " + tdr1 + " exists: loading ... " + fullname );
    boolean ret = DrawingIO.doLoadDataStream( this, tdr1, 0, 0, /* missingSymbols, */ localPalette, null, false, null ); // no plot_name
    if ( ret ) {
      BrushManager.makeEnabledListFromPalette( localPalette, false ); // ENABLED_LIST false: do not reset symbols "enabled"
      if ( link_sections ) {
        if ( fullname.startsWith( TDInstance.survey ) ) {
          int len = TDInstance.survey.length() + 1;
          if ( len < fullname.length() ) {
            linkSections( fullname.substring( len ) );
          }
        } else {
          linkSections( fullname );
        }
      }
      if ( fullname != null ) addManagerToCache( fullname );
    } else {
      TDLog.e( "file " + tdr1 + " failed to load" );
      BrushManager.makeEnabledListFromConfig();
      ItemDrawer.resetRecentSymbols();
    }
    return ret;
  }

  /** load a sketch from file input stream
   * @param fis            file input stream
   * @param fullname       sketch fullname (= survey-plot)
   * @note called only by DrawingWindow THEDIT
   */
  boolean modeloadFileStream( FileInputStream fis, String fullname )
  {
    boolean ret = false;
    SymbolsPalette localPalette = BrushManager.preparePalette();
    // FIXME-MISSING if ( missingSymbols != null ) missingSymbols.resetSymbolLists();
    if ( fis != null ) {
      DataInputStream dis = new DataInputStream( fis );
      // TDLog.v( "file " + tdr1 + " exists: loading ... " + fullname );
      String filename = fullname;
      String survey_name = "survey";
      String plot_name   = "plot";
      ret = DrawingIO.doLoadDataInputStream( this, dis, 0, 0, survey_name, filename, localPalette, null, true, plot_name ); 
      if ( ret ) {
        BrushManager.makeEnabledListFromPalette( localPalette, false ); // ENABLED_LIST false: do not reset symbols "enabled"
      } else {
        TDLog.e( "file " + fullname + " failed to load" );
        BrushManager.makeEnabledListFromConfig();
        ItemDrawer.resetRecentSymbols();
      }
    }
    return ret;
  }

  /** link xsections to station names
   * @param name   name of xsections parent plot
   */
  private void linkSections( String name ) 
  { 
    // TDLog.v("Drawing Surface: link sections " + name );
    if ( name != null ) commandManager.linkSections( name );
  }

  void linkAllSections( String name1, String name2, boolean overview ) 
  {
    // TDLog.v("Drawing Surface: link sections " + name1 + " " + name2 );
    if ( overview ) { // OverviewWindow
      if ( mCommandManager3 != null && name1 != null ) mCommandManager3.linkSections( name1 );
    } else {
      if ( mCommandManager1 != null && name1 != null ) mCommandManager1.linkSections( name1 );
      if ( mCommandManager2 != null && name2 != null ) mCommandManager2.linkSections( name2 );
    }
  }

  // -----------------------------------------------------------------------------
  // EXPORT

  static void exportAsTCsx( PrintWriter pw, long type, String survey, String cave, String branch, /* String session, */
                           DrawingCommandManager cm, List< PlotInfo > all_sections, List< PlotInfo > sections )
  {
    if ( PlotType.isProfile( type ) ) {
      // TDLog.v("CSX profile ...");
      // FIXME OK PROFILE to check
      if ( cm != null ) {
        cm.exportAsTCsx( pw, survey, cave, branch, /* session, */ all_sections, sections );
      }
    } else if ( type == PlotType.PLOT_PLAN ) {
      // TDLog.v("CSX plan  ...");
      if ( cm != null ) {
        cm.exportAsTCsx( pw, survey, cave, branch, /* session, */ all_sections, sections );
      }
    }
  }


  // static void exportAsCsx( PrintWriter pw, long type, String survey, String cave, String branch, /* String session, */
  //                          DrawingCommandManager cm, List< PlotInfo > all_sections, List< PlotInfo > sections )
  // {
  //   if ( PlotType.isProfile( type ) ) {
  //     // FIXME OK PROFILE to check
  //     if ( cm != null ) {
  //       cm.exportAsCsx( pw, survey, cave, branch, /* session, */ all_sections, sections );
  //     }
  //   } else if ( type == PlotType.PLOT_PLAN ) {
  //     if ( cm != null ) {
  //       cm.exportAsCsx( pw, survey, cave, branch, /* session, */ all_sections, sections );
  //     }
  //   } else { // should never happen, but it happens for X-Sections
  //     pw.format("    <layers>\n");
  //     pw.format("      <layer name=\"Base\" type=\"0\">\n");
  //     pw.format("         <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Soil\" type=\"1\">\n");
  //     pw.format("        <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Water and floor morphologies\" type=\"2\">\n");
  //     pw.format("        <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Rocks and concretions\" type=\"3\">\n");
  //     pw.format("        <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Ceiling morphologies\" type=\"4\">\n");
  //     pw.format("        <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Borders\" type=\"5\">\n");
  //     pw.format("        <items>\n");
//       pw.format("          <item layer=\"5\" name=\"Esempio bezier\" type=\"4\" category=\"1\" linetype=\"2\" mergemode=\"0\">\n");
//       pw.format("            <pen type="1" />
//       pw.format("            <points data="-6.69 1.04 B -6.51 1.58 -5.85 2.21 -5.04 2.63 -3.81 2.93 -1.56 2.57 -0.45 2.06 0.00 1.46 0.87 1.31 1.20 -0.17 1.29 -1.13 1.17 -2.24 0.93 -2.75 0.18 -4.85 1.83 -5.09 2.76 -5.78 3.21 -5.93 " />
//       pw.format("          </item>
//       pw.format("          <item layer="5" name="Esempio spline" type="4" category="1" linetype="1" mergemode="0">
//       pw.format("            <pen type="1" />
//       pw.format("            <points data="-3.30 6.26 B -3.12 6.80 -2.46 7.43 -1.65 7.85 -0.42 8.15 1.83 7.79 2.94 7.28 3.39 6.68 4.26 6.53 4.68 5.08 4.68 4.09 4.56 2.98 4.32 2.47 3.57 0.37 5.22 0.13 6.15 -0.56 6.60 -0.71 " />
//       pw.format("          </item>
//       pw.format("          <item layer="5" name="Esempio rette" type="4" category="1" linetype="0" mergemode="0">
//       pw.format("            <pen type="1" />
//       pw.format("            <points data="-9.60 -3.47 B -8.97 -2.81 -7.71 -2.27 -6.45 -2.21 -4.92 -2.75 -4.38 -3.11 -3.69 -3.92 -3.45 -4.70 -3.36 -6.80 -2.79 -8.06 -2.34 -8.39 -0.42 -8.93 " />
//       pw.format("          </item>
  //     pw.format("        </items>\n");
  //     pw.format("      </layer>\n");
  //     pw.format("      <layer name=\"Signs\" type=\"6\">\n");
  //     pw.format("        <items />\n");
  //     pw.format("      </layer>\n");
  //     pw.format("    </layers>\n");
  //   }
  // }

  void setSplayAlpha( boolean on ) { if ( mCommandManager3 != null ) mCommandManager3.setSplayAlpha(on); }
  
  // ----------------------------------------------------------------
  // station splays

  /** toggle splay display at a station
   * @param st_name   station name
   * @param on        whether to add the station to the ON list
   * @param off       whether to add the station to the OFF list
   */
  void toggleStationSplays( String st_name, boolean on, boolean off ) { mStationSplay.toggleStationSplays( st_name, on, off ); }

  /** @return true if the stations on the ON list
   * @param st_name   station name
   */
  boolean isStationSplaysOn( String st_name ) { return mStationSplay.isStationSplaysOn( st_name ); }

  /** @return true if the stations on the OFF list
   * @param st_name   station name
   */
  boolean isStationSplaysOff( String st_name ) { return mStationSplay.isStationSplaysOff( st_name ); }

  /** show splays at a station - only for xsections
   * @param station    station
   */
  void showStationSplays( String station ) { mStationSplay.showStationSplays( station ); }

  /** hide splays at a station - only for xsections
   * @param station    station
   */
  void hideStationSplays( String station ) { mStationSplay.hideStationSplays( station ); }

  /** restore stations on/off after a xsection
   */
  void resetStationSplays() { mStationSplay.resetRestore(); }
  
  /** set the station xsection to the section points
   * @param xsection_plan  plan-view xsectiond or overview xsections
   * @param xsection_ext   profile-view xsections or null
   * @param type2          type of profile or type of view
   */
  void setStationXSections( List< PlotInfo > xsection_plan, List< PlotInfo > xsection_ext, long type2, boolean overview )
  {
    // TDLog.v("Drawing Surface: set station X sections " +  xsection_plan.size() + " " + xsection_ext.size() );
    if ( overview ) { // OverviewWindow
      if ( mCommandManager3 != null && xsection_plan != null ) mCommandManager3.setStationXSections( xsection_plan, type2 );
    } else { // DrawingWindow
      if ( mCommandManager1 != null && xsection_plan != null ) mCommandManager1.setStationXSections( xsection_plan, PlotType.PLOT_PLAN );
      if ( mCommandManager2 != null && xsection_ext  != null ) mCommandManager2.setStationXSections( xsection_ext,  type2 );
    }
  }

  /** @return the section area
   * @note only for x-sections
   */
  float computeSectionArea()
  {
    return commandManager.computeSectionArea();
  }

  /** delete a section-line
   * @param line   section-line
   * @param scrap  name of the scrap of the line
   */
  void deleteSectionLine( DrawingLinePath line, String scrap )
  {
    isDrawing = true;
    EraseCommand cmd = new EraseCommand();
    commandManager.deleteSectionLine( line, scrap, cmd );
    commandManager.deleteSectionPoint( scrap, cmd );
    commandManager.addEraseCommand( cmd );
  }

  /** @return true if there are plot outlines
   */
  boolean hasPlotOutline() { return commandManager.hasPlotOutline(); }
  
  /** clear the plot outlines
   */
  void clearPlotOutline() { commandManager.clearPlotOutline(); }

  List<DrawingLinePath> addScrapDataStream( String tdr, float xdelta, float ydelta )
  {
    commandManager.clearPlotOutline( );
    return DrawingIO.doLoadOutlineDataStream( this, tdr, xdelta, ydelta, null, -1 );
  }

  // @param name xsection scrap name ( survey_name + "-" + xsection_id )
  // boolean hasXSectionOutline( String name ) { return commandManager.hasXSectionOutline( name ); }

  /** insert the outline of a xsection
   * @param name       xsection scrap name ( survey_name + "-" + xsection_id )
   * @param scrap_id   id of the scrap of the section point
   * @param tdr        xsection tdr pathname
   * @param xdelta     ???
   * @param ydelta     ???
   */
  List<DrawingLinePath> setXSectionOutline( String name, int scrap_id, String tdr, float xdelta, float ydelta )
  {
    // TDLog.v("Drawing Surface: set XSection outline " + name );
    return DrawingIO.doLoadOutlineDataStream( this, tdr, xdelta, ydelta, name, scrap_id );
  }

  /** @return the section point of a given x-section
   * @param scrap_name    X-section fullname
   */
  DrawingPointPath findSectionPoint( String scrap_name )
  {
    // TDLog.v("find section point " + scrap_name );
    return commandManager.findSectionPoint( scrap_name );
  }

  /** @return the section line of a given x-section
   * @param scrap_name    X-section fullname
   */
  DrawingLinePath findSectionLine( String scrap_name )
  {
    // TDLog.v("find section line " + scrap_name );
    return commandManager.findSectionLine( scrap_name );
  }

  /** set all leg xsection outlines
   * @param cm  command manage index (1 plan, 2 profile, 3 overview)
   */
  void setAllXSectionOutlines( int cm )
  {
    // TDLog.v("Drawing Surface: set all XSection outlines: CM " + cm );
    // PROBLEM: section points are in scraps, xsection outlines are in command manager
    DrawingCommandManager save_cmd = commandManager;
    if ( cm == 3 ) { // OverviewWindpw
      commandManager = mCommandManager3;
    } else {
      commandManager = ( cm == 1 )? mCommandManager1 : mCommandManager2;
    }
    if ( commandManager == null ) {
      TDLog.e("null command manager");
      commandManager = save_cmd;
      return;
    }

    List< DrawingPointPath > pts = commandManager.getSectionPoints();
    for ( DrawingPointPath pt : pts ) {
      if ( ! BrushManager.isPointSection( pt.mPointType ) ) continue; 
      String name = pt.getOption( TDString.OPTION_SCRAP );
      if ( name != null ) {
        String tdr = TDPath.getTdrFileWithExt( name );
        int scrap_id = pt.mScrap;
        List<DrawingLinePath> outline = setXSectionOutline( name, scrap_id, tdr, pt.cx-DrawingUtil.CENTER_X, pt.cy-DrawingUtil.CENTER_Y );
        pt.setOutline( outline ); // FIX_XSECTION
      }
    }

    commandManager = save_cmd;
  }
    
  /** clear an xsection outline
   * @param point section point
   * @param name xsection scrap name ( survey_name + "-" + xsection_id ) - unused
   */
  void clearXSectionOutline( DrawingPointPath point, String name )
  {
    if ( point != null ) {
      point.setOutline( null );
    }
    // commandManager.clearXSectionOutline( name ); // FIX_XSECTION
  }

  // shift X-Sections in the plan and in the profile
  void shiftXSections( NumStation st )
  {
    // TDLog.v("shift X-Sections: " + st.e + " " + st.s + " " + st.h + " " + st.v );
    if ( mCommandManager1 != null ) mCommandManager1.shiftXSections( 20*(float)st.e, 20*(float)st.s );
    if ( mCommandManager2 != null ) mCommandManager2.shiftXSections( 20*(float)st.h, 20*(float)st.v );
  }

  /** recover the symbols types
   */
  void recoverSymbols() { commandManager.recoverSymbols(); }

  /** @returni true if there is a sectioon-point at a given scrap name
   * @param name   xsection scrap name
   */
  boolean hasSectionPointWithScrapName( String name ) { return (commandManager == null)? false : commandManager.hasSectionPointWithScrapName( name ); }

  /** clip a line to the scrap outline
   * @param line  line to clip
   * @param clip_mode  clipping mode
   */
  void clipLine( DrawingLinePath line, int clip_mode ) { if ( commandManager != null ) commandManager.clipLine( line, clip_mode ); }

  /** clip an area to the scrap outline
   * @param area  area to clip
   */
  void clipArea( DrawingAreaPath area ) { if ( commandManager != null ) commandManager.clipArea( area ); }

  void sideDragHighlight( boolean highlight ) { if ( commandManager != null ) commandManager.sideDragHighlight( highlight ); }

}
