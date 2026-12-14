/* @file DBlock.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief TopoDroid DistoX survey data
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDMath;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.math.TDVector;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.LegType;
import com.topodroid.types.BlockType;
import com.topodroid.types.ExtendType;
import com.topodroid.types.ShotType;
import com.topodroid.dev.cavway.CavwayConst;


// import java.lang.Long;
import java.io.StringWriter;
import java.io.PrintWriter;
import java.util.Locale;

import android.view.View;
// import android.widget.TextView;

import android.graphics.Paint; // custom paint

public class DBlock
{
  private View mView;     // view of this dblock in the list
  // private int    mPos; // position in the list
  private int mVisible;   // whether this data is visible in the list: one of View.VISIBLE, View.GONE, View.INVISIBLE
  boolean mMultiSelected; // whether the block is in multiselect list
  private Paint mPaint;   // user-set block color

  // shot data:
  public long   mId;
  public long   mTime;     // database time
  private long  mSurveyId;
  // private String mName;
  public String mFrom;     // N.B. mfrom and mTo must be not null - can be empty
  public String mTo;
  public float mLength;    // meters
  public float mBearing;   // degrees
  public float mClino;     // degrees
  public float mRoll;      // degrees
  public float mAcceleration;
  public float mMagnetic;
  public float mDip;       // degrees
  public float mDepth;     // depth at from station (diving mode)
  public String mComment;
  public long mIdx = 0;

  int  mExtend;
  private long mFlag;     
  private long mCavwayFlag = 0;
  // block type is a superset of the leg-type which is in the database table
  private int  mBlockType;     // data type: 0=BLANK, 1=LEG, 2=SEC_LEG, 3=BLANK_LEG, 4=BACK_LEG, 5=BUNDER, 6=SPLAY, ... 
  private int  mShotType;      // 0: DistoX, 1: manual, -1: DistoX backshot ... @see ShotType
  boolean mWithPhoto;
  private boolean mFailBacksplay;  // whether this splay failed to backsight the preceeding leg

  private boolean mMultiBad; // whether it disagree with siblings
  private float mStretch;    // fractional part of the extend - FIXME_STRETCH
  private String mAddress;   // DistoX address - used only in exports
  // boolean mWasRecent = false; // REVISE_RECENT

  long mRawMx = 0; // (M1x,M2x) in four bytes of a long: M1x.high M1x.low M2x.high M2x.low
  long mRawMy = 0;
  long mRawMz = 0;
  long mRawGx = 0;
  long mRawGy = 0;
  long mRawGz = 0;

  int mIndex = 0;      // BRIC index | Cavway scan-set
  long mDeviceTime = 0; // device tiem [s]

  // ------------------------------------------------------------------
  // FLAGS

  public static final long FLAG_SURVEY     =  0; // flags
  public static final long FLAG_SURFACE    =  1;
  public static final long FLAG_DUPLICATE  =  2;
  public static final long FLAG_COMMENTED  =  4; // unused // FIXME_COMMENTED
  public static final long FLAG_NO_PLAN    =  8;
  public static final long FLAG_NO_PROFILE = 16;
  public static final long FLAG_NONE       = 24; // 16 | 8
  public static final long FLAG_BACKSHOT   = 32; // BACKSHOT - backsight leg
  public static final long FLAG_TAMPERED   = 64;
  public static final long FLAG_BACKSPLAY  =128; // 1 << 7 - backsight splay
  public static final long FLAG_ARTIFICIAL =256; // 1 << 8 - backsight splay
  public static final long FLAG_APPROXIMATE=512; // 1 << 8 - backsight splay

  static final long FLAG_SURFACE_DUPLICATE_COMMENTED = 7; // FLAG_SURFACE | FLAG_DUPLICATE | FLAG_COMMENTED 
  static final long FLAG_SURFACE_DUPLICATE_COMMENTED_ARTIFICIAL = 263; // FLAG_SURFACE | FLAG_DUPLICATE | FLAG_COMMENTED | FLAG_ARIFICIAL
  static final long FLAG_SURFACE_DUPLICATE_COMMENTED_BACKSHOT = 39; // FLAG_SURFACE | FLAG_DUPLICATE | FLAG_COMMENTED | FLAG_BACKSHOT
  static final long FLAG_SURFACE_DUPLICATE_COMMENTED_BACKSHOT_ARTIFICIAL = 295; // FLAG_SURFACE | FLAG_DUPLICATE | FLAG_COMMENTED | FLAG_BACKSHOT | FLAG_ARIFICIAL

  static final long FLAG_NO_EXTEND     = 257; // used only in search dialog 256+1
  static final long FLAG_REVERSE_SPLAY = 258; // used only in search dialog 256+2

  static final long FLAG_MASK     =  0xffff; // mask of the topodroid flag
  static final long FLAG_CAVWAY   = 0xf0000; // mask of the cavway flag

  /** @return the block ID or the bric-index if the proper setting is active
   * @nore used only by the DBlockAdapter
   */
  long getBlockIndexOrId() 
  {
    if ( TDSetting.mBricIndexIsId ) {
      return ( mIndex > 0 )? mIndex : mId;
    } 
    return mId;
  }


  /** test if a flag is set
   * @param flag     flag to test
   * @return true if the flag is set
   */
  boolean hasFlag( long flag ) { return (mFlag & flag) == flag; }

  /** @return the Cavway flag: 0=none, 7=feature, 6=ridge, 5=backsight, 4=generic
   */
  public int cavwayFlag() { return (int)( mFlag >> 16 ); } // { return ( mFlag & FLAG_CAVWAY ) >> 16; }

  /** @return the Cavway part of the flag: 0=none, 7=feature, 6=ridge, 5=backsight, 4=generic
   * @param flag  input flag
   */
  public static int cavwayFlag( long flag ) { return (int)( flag >> 16 ); }

  /** @return the cavway bits of the flag
   */
  public long cavwayBits() { return mFlag & FLAG_CAVWAY; }

  public boolean isSurvey()    { return (mFlag & FLAG_MASK)       == FLAG_SURVEY; }
  public boolean isSurface()   { return (mFlag & FLAG_SURFACE)    == FLAG_SURFACE; }
  public boolean isDuplicate() { return (mFlag & FLAG_DUPLICATE)  == FLAG_DUPLICATE; }
  public boolean isCommented() { return (mFlag & FLAG_COMMENTED)  == FLAG_COMMENTED; } // FIXME_COMMENTED
  public boolean isNoPlan()    { return (mFlag & FLAG_NO_PLAN)    == FLAG_NO_PLAN; }
  public boolean isNoProfile() { return (mFlag & FLAG_NO_PROFILE) == FLAG_NO_PROFILE; }
  public boolean isNone()      { return (mFlag & FLAG_NONE)       == FLAG_NONE; }
  public boolean isBackshot()  { return (mFlag & FLAG_BACKSHOT)   == FLAG_BACKSHOT; } // BACKSHOT LEG
  public boolean isTampered()  { return (mFlag & FLAG_TAMPERED)   == FLAG_TAMPERED; }
  public boolean isBackSplay() { return (mFlag & FLAG_BACKSPLAY ) == FLAG_BACKSPLAY; } // BACKSIGHT SPLAY
  public boolean isArtificial() { return (mFlag & FLAG_ARTIFICIAL ) == FLAG_ARTIFICIAL; } // ARTIFICIAL

  /** @return true if the cavway flag has the requested value
   * @param f   requested flag value
   */
  public boolean isCavwayFlag( int f ) { return ((mFlag >> 16) & f) == f; }

  // static boolean isSurvey(int flag) { return flag == FLAG_SURVEY; }
  public static boolean isSurface(long flag)   { return (flag & FLAG_SURFACE)    == FLAG_SURFACE; }
  public static boolean isDuplicate(long flag) { return (flag & FLAG_DUPLICATE)  == FLAG_DUPLICATE; }
  public static boolean isCommented(long flag) { return (flag & FLAG_COMMENTED)  == FLAG_COMMENTED; } // FIXME_COMMENTED
  public static boolean isNoPlan(long flag)    { return (flag & FLAG_NO_PLAN)    == FLAG_NO_PLAN; }
  public static boolean isNoProfile(long flag) { return (flag & FLAG_NO_PROFILE) == FLAG_NO_PROFILE; }
  public static boolean isNone(long flag)      { return (flag & FLAG_NONE)       == FLAG_NONE; }
  public static boolean isBackshot(long flag)  { return (flag & FLAG_BACKSHOT)   == FLAG_BACKSHOT; } // BACKSHOT LEG
  public static boolean isTampered(long flag)  { return (flag & FLAG_TAMPERED)   == FLAG_TAMPERED; }
  public static boolean isBackSplay(long flag) { return (flag & FLAG_BACKSPLAY ) == FLAG_BACKSPLAY; } // BACKSIGHT SPLAY
  public static boolean isArtificial(long flag) { return (flag & FLAG_ARTIFICIAL ) == FLAG_ARTIFICIAL; } // ARTIFICIAL

  public void setTampered() { mFlag |= FLAG_TAMPERED; }
  public void clearTampered() { mFlag &= ~FLAG_TAMPERED; }

  /** set the backsplay flag-bit
   */
  public void setBackSplay() { mFlag |= FLAG_BACKSPLAY; }

  /** clear the backsplay flag-bit and set the backsight-check failure to false
   */
  public void clearBackSplay()
  { 
    mFlag &= ~FLAG_BACKSPLAY;
    mFailBacksplay = false;
  }

  /** @return whether the shot failed the backsight-splay check
   */
  public boolean failBacksplay()  { return mFailBacksplay; }

  void clearFlagDuplicateSurfaceCommented() { mFlag &= ~FLAG_SURFACE_DUPLICATE_COMMENTED; }
  void clearFlagDuplicateSurfaceCommentedBackshot() { mFlag &= ~FLAG_SURFACE_DUPLICATE_COMMENTED_BACKSHOT; } // BACKSHOT

  /** set the block flag to a given bit-string
   * @param flag    new flag bit-string
   * @return the new shot flag
   * @note TAMPERED and CAVWAY flags are not reset
   */
  long resetFlag( long flag ) 
  { 
    // TDLog.v("BLK " + mId + " reset flag " + mFlag + " -> " + flag + " tempered: " + ((flag&FLAG_TAMPERED) != 0) );
    mFlag = flag | ( mFlag & FLAG_TAMPERED ) | ( mFlag & FLAG_CAVWAY );
    return mFlag;
  }

  void setFlagFully( long flag ) { mFlag = flag; }

  // /** set a flag value(s)
  //  * @param flag    flag value(s) to set
  //  */
  // void setFlagBit( long flag ) { mFlag |= flag; TDLog.v("BLK " + mId + " set flag " + ((flag&FLAG_TAMPERED) != 0 ) ); }

  // /** clear a flag value(s)
  //  * @param flag   flag value(s) to clear
  //  */
  // void clearFlag( long flag ) { mFlag &= ~flag; }

  /** @return the block flag (cavway bits masked off)
   */
  public long getFlag() { return mFlag & 0xffff; }

  /** @return the block full flag (cavway bits not masked off)
   */
  public long getFlagFully() { return mFlag; }

  /** set the block visibility
   * @param visible  block visibility - must be one of View.VISIBLE, View.INVISIBLE, View.GONE
   */
  public void setVisible( int visible ) { mVisible = visible; }

  /** @return the block visibility - one of View.VISIBLE, View.INVISIBLE, View.GONE
   */
  public int getVisible() { return mVisible; }

  /** test if the block is not visible (ie it is a blunder)
   * @return true if the block is not visible
   */
  public boolean isNotVisible() { return mVisible == View.GONE; }

  /** get the reduced flag (lowest three bits)
   * @return the reduced flag
   */
  public int  getReducedFlag() { return (int)(0x07 & mFlag); } // survey-surface-duplicate-commented part of the flag

  // ------------------------------------------------------------------

  /** get the type of this block
   * @return the block type
   */
  int getBlockType() { return mBlockType; }

  /** set the type "BLANK_LEG" - only if the type was BLANK
   */
  void setTypeBlankToLeg( ) { if ( mBlockType == BlockType.BLANK ) mBlockType = BlockType.BLANK_LEG; }

  /** set the type MAIN_LEG
   */
  void setTypeLeg()  { mBlockType = BlockType.MAIN_LEG; }

  /** set the type SEC_LEG
   */
  void setTypeSecLeg()  { mBlockType = BlockType.SEC_LEG; }

  /** set the type BACK_LEG
   */
  void setTypeBackLeg() { mBlockType = BlockType.BACK_LEG; }

  // /** set the type MAIN_LEG
  //  */
  // void setTypeMainLeg()  { mBlockType = BlockType.MAIN_LEG; }

  /** set the type generic SPLAY
   */
  void setTypeSplay()   { mBlockType = BlockType.SPLAY; }
  
  /** set the type BLANK
   */
  void setTypeBlank()   { mBlockType = BlockType.BLANK; }
  
  /** set the block type
   * @param type   new block type
   */
  void resetBlockType( int type ) { mBlockType = type; }

  /** @return true if the block type is BLANK or BLANK_LEG
   */
  public boolean isTypeBlank() { return mBlockType == BlockType.BLANK || mBlockType == BlockType.BLANK_LEG; }

  /** @return true if the block type is BLANK
   */
  public boolean isBlank() { return mBlockType == BlockType.BLANK; }

  /** @return true if the block type is MAIN_LEG or BACK_LEG
   */
  public boolean isLeg() { return mBlockType == BlockType.MAIN_LEG || mBlockType == BlockType.BACK_LEG; }

  /** @return true if the block type is MAIN_LEG
   */
  public boolean isMainLeg() { return mBlockType == BlockType.MAIN_LEG; }

  /** @return true if the block type is BACK_LEG
   */
  public boolean isBackLeg() { return mBlockType == BlockType.BACK_LEG; }

  /** @return true if the block type is SEC_LEG
   */
  public boolean isSecLeg() { return mBlockType == BlockType.SEC_LEG; }

  /** @return true if the block type is any LEG
   */
  public boolean isAnyLeg() { return mBlockType == BlockType.SEC_LEG || mBlockType == BlockType.MAIN_LEG || mBlockType == BlockType.BACK_LEG; }

  /** @return true if the given type is (any) SPLAY
   * @param t   given type
   */
  public static boolean isSplay( int t ) { return t >= BlockType.SPLAY; }

  /** @return true if the block type is (any) SPLAY
   */
  public boolean isSplay()      { return mBlockType >= BlockType.SPLAY; }

  /** @return true if the block type is (any) SPLAY and is reverse
   */
  public boolean isReverseSplay() { return mBlockType >= BlockType.SPLAY && TDString.isNullOrEmpty( mFrom ); }

  /** @return true if the block type is a special SPLAY
   */
  public boolean isOtherSplay() { return mBlockType >  BlockType.SPLAY; }

  /** @return true if the block type is a generic SPLAY
   */
  public boolean isPlainSplay() { return mBlockType == BlockType.SPLAY; }

  /** @return true if the block type is a cross SPLAY
   */
  public boolean isXSplay()     { return mBlockType == BlockType.X_SPLAY || mBlockType == BlockType.XSCAN; }

  /** @return true if the block type is a horizontal SPLAY
   */
  public boolean isHSplay()     { return mBlockType == BlockType.H_SPLAY || mBlockType == BlockType.HSCAN; }

  /** @return true if the block type is a vertical SPLAY
   */
  public boolean isVSplay()     { return mBlockType == BlockType.V_SPLAY || mBlockType == BlockType.VSCAN; }

  /** @return true if the block type is a scan SPLAY
   */
  public boolean isScan()       { return mBlockType >= BlockType.SCAN && mBlockType <= BlockType.VSCAN; }
  public boolean isXScan()      { return mBlockType == BlockType.XSCAN; }
  public boolean isHScan()      { return mBlockType == BlockType.HSCAN; }
  public boolean isVScan()      { return mBlockType == BlockType.VSCAN; }

  /** @return the block leg-type
   */
  long getLegType() { return LegType.BlockToLeg[ mBlockType ]; }

  /** set the block type from the leg-type
   * @param leg_type    leg type
   * @note keeping the distinction between leg-type (DB flag) and block-type is one of the LEGACY ISSUES
   */
  void setBlockTypeFromLegType( int leg_type )
  {
     // switch ( leg_type ) { // @see LegType
     //   case LegType.EXTRA:   mBlockType = BlockType.SEC_LEG;     break; // 1
     //   case LegType.XSPLAY:  mBlockType = BlockType.X_SPLAY;     break; // 2
     //   case LegType.BACK:    mBlockType = BlockType.BACK_LEG;    break; // 3
     //   case LegType.HSPLAY:  mBlockType = BlockType.H_SPLAY;     break; // 4
     //   case LegType.VSPLAY:  mBlockType = BlockType.V_SPLAY;     break; // 5
     //   case LegType.SCAN:    mBlockType = BlockType.SCAN;        break; // 6
     //   case LegType.XSCAN:   mBlockType = BlockType.XSCAN;       break;
     //   case LegType.HSCAN:   mBlockType = BlockType.HSCAN;       break;
     //   case LegType.VSCAN:   mBlockType = BlockType.VSCAN;       break; // 9
     //   // case LegType.BLUNDER: mBlockType = BlockType.BLUNDER; break;  // 10
     //   default: // case LegTypeNORMAL: // 0
     //     if ( isSplay() ) {
     //       mBlockType = BlockType.SPLAY;
     //     } else if ( isLeg() ) {
     //       mBlockType = BlockType.MAIN_LEG;
     //     } else if ( isBlank() ) {
     //       mBlockType = BlockType.BLANK;
     //     } else {
     //       // BlockType.BLANK_LEG not handled FIXME
     //     }
     //     break;
     // }
     
     if ( leg_type >= 0 && leg_type < BlockType.LegToBlock.length ) {
       mBlockType = BlockType.LegToBlock[ leg_type ];
       if ( mBlockType == BlockType.BLANK ) { // @see BlockType
         if ( ! TDString.isNullOrEmpty( mFrom ) ) {
           if ( TDString.isNullOrEmpty( mTo ) ) {
             mBlockType = BlockType.SPLAY;
           } else {
             mBlockType = BlockType.MAIN_LEG;
           }
         } else if ( ! TDString.isNullOrEmpty( mTo ) ) {
           mBlockType = BlockType.SPLAY;
         }
       }
     }
     // TDLog.v( "Block " + mId + " leg type " + leg_type + " ->  block type " + mBlockType + " isSplay " + isSplay() + " isLeg " + isLeg() );
  }
  
  /** @return the color (from the block-type)
   * @note used by the DBlockAdapter
   */
  int getColorByType() { 
    // TDLog.v( "Block " + mId + " block type " + mBlockType + " color " + BlockType.mTypeColor[ mBlockType ] );
    return isTampered()? /* BlockType.mTypeColor[ mBlockType ] | */ 0xffff6666
                       : BlockType.mTypeColor[ mBlockType ];
  }

  // ---------------------------------------------------------------
  // ADDRESS

  /** set the device address
   * @param address   device address
   */
  void setAddress( String address ) { mAddress = address; } // used by DataHelper

  /** @return the device address of this block
   */
  public String getAddress() { return mAddress; } // used by the data exported

  /** @return true if this data has the given MAC address
   * @param mac   MAC address
   */
  public boolean hasAddress( String mac ) { return mac != null && mac.equals( mAddress ); }

  // ---------------------------------------------------------------
  // EXTEND and STRETCH

  // static int getIntExtend( int ext ) { return ( ext < ExtendType.EXTEND_UNSET )? ext : ext - ExtendType.EXTEND_FVERT; }
  public static int getIntExtend( int ext ) { return ext; }
  public static float getReducedExtend( int ext, float stretch ) 
  {
    // if ( ext >= ExtendType.EXTEND_UNSET ) { ext -= ExtendType.EXTEND_FVERT; }
    return ( ext < 2 )? ext + stretch : 0;
  }

  // int getIntExtend() { return ( mExtend < ExtendType.EXTEND_UNSET )? mExtend : mExtend - ExtendType.EXTEND_FVERT; }
  public int getIntExtend() { return mExtend; }
  public float getReducedExtend() { return ( mExtend < 2 )? mExtend + mStretch : 0.0f; }
  public int   getReducedIntExtend() { return ( mExtend < 2 )? mExtend : 0; }

  // int getFullExtend() { return mExtend; } // 20191002 same as getIntExtend()
  void setExtend( int ext, float stretch ) { mExtend = ext; mStretch = stretch; }
  public boolean hasStretch( float stretch ) { return Math.abs( mStretch - stretch ) < 0.01f; }

  /** @return true if the item has non-zero stretch 
   */
  public boolean hasStretch( ) { return Math.abs( mStretch ) > 0.01f; } 

  // void setStretch( float stretch ) { mStretch = stretch; } // UNUSED
  public float getStretch() { return mStretch; }

  // /** @return the float extend - UNUSED
  //  */
  // public float getStretchedExtend() { return mExtend + mStretch; }

  /** flip the block extend and stretch
   * @note called only by ShotWindow
   */
  boolean flipExtendAndStretch()
  {
    mStretch = - mStretch;
    switch ( mExtend ) {
      case ExtendType.EXTEND_LEFT:   mExtend = ExtendType.EXTEND_RIGHT;  return true;
      case ExtendType.EXTEND_RIGHT:  mExtend = ExtendType.EXTEND_LEFT;   return true;
      // case ExtendType.EXTEND_FLEFT:  mExtend = ExtendType.EXTEND_FRIGHT; return true;
      // case ExtendType.EXTEND_FRIGHT: mExtend = ExtendType.EXTEND_FLEFT;  return true;
    }
    return ( Math.abs( mStretch ) > 0.01f );
  }

  /** clear the block extend and stretch
   * @note called only by ShotWindow
   */
  void clearExtendAndStretch()
  {
    mStretch = ExtendType.STRETCH_NONE;
    mExtend  = ExtendType.EXTEND_IGNORE;
  }

  // ----------------------------------------------------------------
  // RECENT and MULTIBAD

  /** @return true if the block is recent
   * a block is recent if
   *   - its id comes after the given id
   *   - its time is no more than 10 seconds before the given time
   */
  boolean isRecent( )
  {
    if ( ! TDSetting.mShotRecent ) return false;
    if ( TDSetting.isConnectionModeContinuous() ) return isTimeRecent( TDUtil.getTimeStamp() );
    return mId >= TDInstance.secondLastShotId;
  }

  /** @return true if this block differs from a given time more recent than the "recent time interval" setting
   *               and is more recent than the second-last shot
   * @param time   timestamp
   */
  private boolean isTimeRecent( long time )
  {
    return mId >= TDInstance.secondLastShotId && (time-mTime) < TDSetting.mRecentTimeout;
  }

  /** @return true if this block disagree with its siblings
   */
  boolean isMultiBad() { return mMultiBad; }

  /** set whether this block disagree with its siblings
   * @param multibad  whether this block disagree with its siblings
   */
  public void setMultiBad( boolean multibad ) { mMultiBad = multibad; }

  // ----------------------------------------------------------------
  // PAINT and VIEW

  /** @return the display view (null if the block is not on display)
   */
  View getView() { return mView; }

  /** set the display view
   * @param view   display view
   * @return true if the block view has changed
   */
  boolean setView( View view ) 
  { 
    if ( mView != view ) {
      mView = view;
      return true;
    }
    return false;
  }

  /** set the color of the background of the view of this block
   * @param color   new background color
   */
  void setBackgroundColor( int color ) { if ( mView != null ) mView.setBackgroundColor( color ); }

  // void setTextColor( int color ) { if ( mView != null ) mView.setTextColor( color ); }

  /** redraw the display view
   */
  void invalidate( ) { if ( mView != null ) mView.invalidate( ); }

  /** @return the block paint
   */
  Paint getPaint() { return mPaint; }

  /** @return the block paint (foreground) user-set color
   */
  int getPaintColor() { return (mPaint==null)? 0 : mPaint.getColor(); }

  /** reset the block user-set paint - set the paint null
   */
  void clearPaint() { 
    // TDLog.v( "Block " + mId + " clear paint");
    mPaint = null;
  }

  /** set the block paint (foreground) user-set color
   * @param color   new foreground color
   */
  void setPaintColor( int color )
  {
    // TDLog.v( "Block " + mId + " set paint color " + color );
    if ( color == 0 ) { 
      mPaint = null;
      // if ( mView != null ) {
      //   TextView tvFrom = (TextView)mView.findViewById( R.id.from );
      //   tvFrom.setBackgroundColor( 0 );
      // }
    } else {
      if ( mPaint == null ) { 
        mPaint = BrushManager.makePaint( color );
      } else {
        mPaint.setColor( color );
      }
      // if ( mView != null ) {
      //   TextView tvFrom = (TextView)mView.findViewById( R.id.from );
      //   tvFrom.setBackgroundColor( color & 0x99ffffff );
      // }
    }
  }

  // ----------------------------------------------------------------

  /** cstr
   * @param f      FROM station
   * @param t      TO station
   * @param d      distance [m]
   * @param b      azimuth [deg]
   * @param c      clino [deg]
   * @param r      roll
   * @param e      extend
   * @param type   block type
   * @param shot_type shot type
   * @note used by PocketTopo parser only
   */
  DBlock( String f, String t, float d, float b, float c, float r, int e, int type, int shot_type )
  {
    // assert( f != null && t != null );
    // mPos  = 0;
    mView    = null; // view is set by the DBlockAdapter
    mVisible = View.VISIBLE;
    mMultiSelected = false;
    mPaint    = null;
    mId       = 0;
    mTime     = 0;
    mSurveyId = 0;
    // mName = TDString.EMPTY;
    mFrom    = f;
    mTo      = t;
    mLength  = d;
    mBearing = b;
    mClino   = c;
    mDepth   = 0.0f;
    mRoll    = r;
    mAcceleration = 0.0f;
    mMagnetic     = 0.0f;
    mDip          = 0.0f;
    mComment   = TDString.EMPTY;
    mExtend    = e;
    mFlag      = FLAG_SURVEY;
    mBlockType = type;
    mShotType  = shot_type; // distox, distox-backshot, or manual
    mWithPhoto = false;
    mMultiBad  = false;  
    mStretch   = 0.0f;
    mAddress   = null;
  }

  /** default cstr
   */
  DBlock()
  {
    // ( String f, String t, float d, float b, float c, float r, int e, int type, int shot_type )
    this( TDString.EMPTY, TDString.EMPTY, 0, 0, 0, 0, ExtendType.EXTEND_RIGHT, BlockType.BLANK, 0 );
    // // mPos  = 0;
    // mView    = null; // view is set by the DBlockAdapter
    // mVisible = View.VISIBLE;
    // mMultiSelected = false;
    // mPaint    = null;
    // mId       = 0;
    // mTime     = 0;
    // mSurveyId = 0;
    // // mName = TDString.EMPTY;
    // mFrom = TDString.EMPTY;
    // mTo   = TDString.EMPTY;
    // mLength  = 0.0f;
    // mBearing = 0.0f;
    // mClino   = 0.0f;
    // mDepth   = 0.0f;
    // mRoll    = 0.0f;
    // mAcceleration = 0.0f;
    // mMagnetic     = 0.0f;
    // mDip          = 0.0f;
    // mComment   = TDString.EMPTY;
    // mExtend    = ExtendType.EXTEND_RIGHT;
    // mFlag      = FLAG_SURVEY;
    // mBlockType = BlockType.BLANK;
    // mShotType  = 0;  // distox
    // mWithPhoto = false;
    // mMultiBad  = false;
    // mStretch   = 0.0f;
    // mAddress   = null;
  }

  /** compute clino from stations depths
   * @param fdepth  depth of FROM station
   * @param tdepth  depth of TO station
   * @return true if the difference between stations depths is less or equal to the length
   */
  public boolean makeClino( float fdepth, float tdepth )
  {
    float v = fdepth - tdepth;
    mClino = TDMath.asind( v / mLength ); // nan if |v| > mLength
    return ( Math.abs(v) <= mLength );
  }

  /** set the type of the shot
   * @param type   shot type
   * @note used only by DataHelper to fill the DBlock
   */
  void setShotType( int type ) { mShotType = type; }

  /** set the block comment
   */
  void setComment( String str ) { mComment = str; }

  /** @return the type of the shot: -1 DistoX-backsight, 0 DistoX, 1 manual
   */
  int  getShotType( ) { return mShotType; }

  /** @return true if the shot type is "DistoX"
   */
  boolean isDistoX() { return mShotType <= 0; } // either ShotType.BACKSIGHT or ShotType.FORESIGHT

  /** @return true if the shot type is "DistoX - backsight" and the setting "backshot" is set
   */
  boolean isDistoXBacksight() { return TDSetting.mDistoXBackshot && mShotType == ShotType.BACKSIGHT; }

  /** @return true if the shot type is "DistoX - foresight"
   */
  boolean isForesight() { return mShotType == ShotType.FORESIGHT; }

  /** @return true if the shot type is "DistoX - backsight"
   */
  boolean isBacksight() { return mShotType == ShotType.BACKSIGHT; }

  /** @return true if the shot type is "manual"
   */
  boolean isManual() { return mShotType == ShotType.MANUAL; } // was > 0

  /** set the block ID
   * @param shot_id     shot (block) ID
   * @param survey_id   survey ID
   */
  void setId( long shot_id, long survey_id )
  {
    mId       = shot_id;
    mSurveyId = survey_id;
  }

  /** set the block name (for forward leg) - UNUSED
   * @param from       FROM station name
   * @param to         TO station name
   */
  void setBlockName( String from, String to ) { setBlockName( from, to, false ); }

  /** set the block name
   * @param from       FROM station name
   * @param to         TO station name
   * @param is_backleg whether the block is a back-leg
   */
  void setBlockName( String from, String to, boolean is_backleg )
  {
    if ( from == null || to == null ) {
      TDLog.e( "FIXME ERROR DBlock::setName() either from or to is null");
      return;
    }
    mFrom = from.trim();
    mTo   = to.trim();
    if ( mFrom.length() > 0 ) {
      if ( mTo.length() > 0 ) {
        mBlockType = is_backleg ? BlockType.BACK_LEG : BlockType.MAIN_LEG;
      } else if ( ! isSplay() ) {
        mBlockType = BlockType.SPLAY;
      }
    } else {
      if ( mTo.length() == 0 /* && mBlockType != BlockType.EXTRA */ ) {
        mBlockType = BlockType.BLANK;
      } else if ( ! isSplay() ) {
        mBlockType = BlockType.SPLAY;
      }
    }
  }

  /** @return the block name, namely "FROM-TO"
   */
  public String Name() { return mFrom + "-" + mTo; }
  
  // x bearing [degrees]
  // public void setBearing( float x ) { // FIXME_EXTEND
  //   mBearing = x;
  //   if ( mBearing < 180 ) {  // east to the right, west to the left
  //     mExtend = ExtendType.EXTEND_RIGHT;
  //   } else {
  //     mExtend = ExtendType.EXTEND_LEFT;
  //   }
  // }

  // {
  //   if ( TDString.isNullOrEmpty( mFrom ) ) {
  //     if ( TDString.isNullOrEmpty( mTo ) ) {
  //       return BlockType.BLANK;
  //     }
  //     return BlockType.SPLAY;
  //   }
  //   if ( TDString.isNullOrEmpty( mTo ) ) {
  //     return BlockType.SPLAY;
  //   }
  //   return BlockType.MAIN_LEG;
  // }

  /** @return the relative angle [in radians] between this block and another block (normal mode)
   * @param b  the other block
   */
  public float relativeAngle( DBlock b )
  {
    float cc, sc, cb, sb;
    cc = TDMath.cosd( mClino );
    sc = TDMath.sind( mClino );
    cb = TDMath.cosd( mBearing ); 
    sb = TDMath.sind( mBearing ); 
    TDVector v1 = new TDVector( cc * sb, cc * cb, sc );
    cc = TDMath.cosd( b.mClino );
    sc = TDMath.sind( b.mClino );
    cb = TDMath.cosd( b.mBearing ); 
    sb = TDMath.sind( b.mBearing ); 
    TDVector v2 = new TDVector( cc * sb, cc * cb, sc );
    return (v1.minus(v2)).length(); // approximation: 2 * asin( dv/2 );
  }

  /** @return true if the relative distance between this block and the another block is smaller that CloseDistance setting (normal mode)
   * @param b  the other block
   * @note blocks are in normal mode
   */
  private boolean checkRelativeDistance( DBlock b )
  {
    float alen = mLength;
    float cc = TDMath.cosd( mClino );
    float sc = TDMath.sind( mClino );
    float cb = TDMath.cosd( mBearing ); 
    float sb = TDMath.sind( mBearing ); 
    TDVector v1 = new TDVector( alen * cc * sb, alen * cc * cb, alen * sc );
    float blen = b.mLength;
    cc = TDMath.cosd( b.mClino );
    sc = TDMath.sind( b.mClino );
    cb = TDMath.cosd( b.mBearing ); 
    sb = TDMath.sind( b.mBearing ); 
    TDVector v2 = new TDVector( blen * cc * sb, blen * cc * cb, blen * sc );
    float d = (v1.minus(v2)).length();
    return ( d/alen + d/blen < TDSetting.mCloseDistance );
  }

  /** @return true if the relative distance between this block and the another block is smaller that CloseDistance setting (diving mode)
   * @param b  the other block
   * @note blocks are in diving mode
   */
  private boolean checkRelativeDistanceDiving( DBlock b )
  {
    float alen = mLength;
    float cb = TDMath.cosd( mBearing ); 
    float sb = TDMath.sind( mBearing ); 
    TDVector v1 = new TDVector( alen * sb, alen * cb, mDepth );
    float blen = b.mLength;
    cb = TDMath.cosd( b.mBearing ); 
    sb = TDMath.sind( b.mBearing ); 
    TDVector v2 = new TDVector( blen * sb, blen * cb, b.mDepth );
    float d = (v1.minus(v2)).length();
    return ( d/alen + d/blen < TDSetting.mCloseDistance );
  }

  /** @return true if the relative distance between this block and the another block is smaller that CloseDistance setting (normal mode)
   * @param b  the other block
   * @note blocks are in normal mode
   */
  private boolean checkRelativeAngle( DBlock b )
  {
    float cc = TDMath.cosd( mClino );
    float sc = TDMath.sind( mClino );
    float cb = TDMath.cosd( mBearing ); 
    float sb = TDMath.sind( mBearing ); 
    TDVector v1 = new TDVector( cc * sb, cc * cb, sc );
    cc = TDMath.cosd( b.mClino );
    sc = TDMath.sind( b.mClino );
    cb = TDMath.cosd( b.mBearing ); 
    sb = TDMath.sind( b.mBearing ); 
    TDVector v2 = new TDVector( cc * sb, cc * cb, sc );
    float d = (v1.minus(v2)).length();
    return ( d < 2 * TDSetting.mCloseDistance );
  }

  /** @return true if the relative distance between this block and the another block is smaller that CloseDistance setting (diving mode)
   * @param b  the other block
   * @note blocks are in diving mode
   */
  private boolean checkRelativeAngleDiving( DBlock b )
  {
    float alen = mLength;
    float cb = TDMath.cosd( mBearing ); 
    float sb = TDMath.sind( mBearing ); 
    float sc = mDepth / alen;
    float cc = TDMath.sqrt( 1 - sc*sc );
    TDVector v1 = new TDVector( cc * sb, cc * cb, sc );
    float blen = b.mLength;
    cb = TDMath.cosd( b.mBearing ); 
    sb = TDMath.sind( b.mBearing ); 
    sc = b.mDepth / blen;
    cc = TDMath.sqrt( 1 - sc*sc );
    TDVector v2 = new TDVector( cc * sb, cc * cb, sc );
    float d = (v1.minus(v2)).length();
    return ( d < 2 * TDSetting.mCloseDistance );
  }

  /** @return true if this shot is within relative distance from another shot
   * @param b   the other shot
   */
  public boolean isRelativeDistance( DBlock b )
  {
    if ( b == null ) return false;
    return ( TDInstance.datamode == SurveyInfo.DATAMODE_DIVING )? checkRelativeDistanceDiving( b ) : checkRelativeDistance( b );
  }

  /** @return true if this shot is within relative direction angle from another shot
   * @param b   the other shot
   */
  public boolean isRelativeAngle( DBlock b )
  {
    if ( b == null ) return false;
    return ( TDInstance.datamode == SurveyInfo.DATAMODE_DIVING )? checkRelativeAngleDiving( b ) : checkRelativeAngle( b );
  }

  // -------------------------------------------------------------
  // STRING presentations

  /** @return the block data, in normal mode, fully-formatted
   * @param show_id   whether to include the block ID
   */
  String toStringNormal( boolean show_id )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;

    // TDLog.Log( TDLog.LOG_DATA,
    //   "DBlock::toString From " + mFrom + " To " + mTo + " data " + mLength + " " + mBearing + " " + mClino );
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    if ( show_id ) pw.format("%d ", mId );
    pw.format(Locale.US, "<%s-%s> %.2f %.1f %+.1f [%c",
      mFrom, mTo,
      mLength*ul, mBearing*ua, mClino*ua, ExtendType.mExtendTag[ mExtend + 1 ] ); // FIXME mStretch
    formatFlagPhoto( pw );
    formatComment( pw );
    // TDLog.Log( TDLog.LOG_DATA, sw.getBuffer().toString() );
    return sw.getBuffer().toString();
  }

  /** @return the block data, in diving mode, fully-formatted
   * @param show_id   whether to include the block ID
   */
  String toStringDiving( boolean show_id )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;

    // TDLog.Log( TDLog.LOG_DATA,
    //   "DBlock::toString From " + mFrom + " To " + mTo + " data " + mLength + " " + mBearing + " " + mClino );
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    if ( show_id ) pw.format("%d ", mId );
    pw.format(Locale.US, "<%s-%s> %.2f %.1f %.2f [%c",
      mFrom, mTo,
      mLength*ul, mBearing*ua, mDepth*ul, ExtendType.mExtendTag[ mExtend + 1 ] ); // FIXME mStretch
    formatFlagPhoto( pw );
    formatComment( pw );
    // TDLog.Log( TDLog.LOG_DATA, sw.getBuffer().toString() );
    return sw.getBuffer().toString();
  }

  /** @return the block data, in normal mode, short-formatted
   * @param show_id   whether to include the block ID
   */
  public String toShortStringNormal( boolean show_id )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    if ( show_id ) pw.format("%d ", mId );
    pw.format(Locale.US, "<%s-%s> %.2f %.1f %.1f", mFrom, mTo, mLength*ul, mBearing*ua, mClino*ua );
    return sw.getBuffer().toString();
  }

  /** @return the block data, in diving mode, short-formatted
   * @param show_id   whether to include the block ID
   */
  String toShortStringDiving( boolean show_id )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    if ( show_id ) pw.format("%d ", mId );
    pw.format(Locale.US, "<%s-%s> %.2f %.1f %.2f", mFrom, mTo, mLength*ul, mBearing*ua, mDepth*ul );
    return sw.getBuffer().toString();
  }

  /** @return the block notes
   */
  String toNote()
  {
    StringWriter sw = new StringWriter();
    PrintWriter pw  = new PrintWriter(sw);
    pw.format("[%c", ExtendType.mExtendTag[ mExtend + 1 ] ); // FIXME mStretch
    formatFlagPhoto( pw );
    formatComment( pw );
    return sw.getBuffer().toString();
  }

  /** @return the data values, in normal format, as a string
   * @param fmt   output format
   */
  String dataStringNormal( String fmt )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;
    return String.format(Locale.US, fmt, mLength*ul, mBearing*ua, mClino*ua );
  }

  /** @return the data values, in diving format, as a string
   * @param fmt   output format
   */
  String dataStringDiving( String fmt )
  {
    float ul = TDSetting.mUnitLength;
    float ua = TDSetting.mUnitAngle;
    return String.format(Locale.US, fmt, mLength*ul, mBearing*ua, mDepth*ul );
  }

  /** @return the distance value as a string
   */
  String distanceString()
  {
    return String.format(Locale.US, "%.2f", mLength * TDSetting.mUnitLength );
  }

  /** @return the azimuth value as a string
   */
  String bearingString()
  {
    if ( mShotType == -1 ) {
      return String.format(Locale.US, "%.1f*", mBearing * TDSetting.mUnitAngle );
    }
    return String.format(Locale.US, "%.1f", mBearing * TDSetting.mUnitAngle );
  }

  /** @return the clino value as a string
   */
  String clinoString()
  {
    if ( mShotType == -1 ) {
      return String.format(Locale.US, "%.1f*", mClino * TDSetting.mUnitAngle );
    }
    return String.format(Locale.US, "%.1f", mClino * TDSetting.mUnitAngle );
  }

  /** @return the depth value as a string
   */
  String depthString()
  {
    return String.format(Locale.US, "%.1f", mDepth * TDSetting.mUnitLength );
  }

  // public String extraString( SurveyAccuracy accu )
  // {
  //   return String.format(Locale.US, "A %.1f  M %.1f  D %.1f", 
  //     accu.deltaAcc( mAcceleration ), 
  //     accu.deltaMag( mMagnetic ), 
  //     accu.deltaDip( mDip ) * TDSetting.mUnitAngle
  //   );
  // }
  
  /** write a closing square bracket, followed by the flag if there is any
   * @param pw   output writer
   */
  private void formatFlagPhoto( PrintWriter pw )
  {
    switch ( cavwayFlag() ) {
      case CavwayConst.FLAG_NONE:
        pw.format("]");
        break;
      case CavwayConst.FLAG_FEATURE: 
        // pw.format("\u2990 ");     // upper tick square bracket
        pw.format("]\u20f0");        // combining asterisc
        // pw.format("\u066D");     // five point star
        // pw.format("\u07B0 ");     // Thaana Sukun
        // pw.format("]\u02E3");        // upper big x
        // pw.format("]\u2DEF");        // combining X
        break;
      case CavwayConst.FLAG_RIDGE:
        // pw.format("\u2773");         // curved bracket
        pw.format("\u27E7");         // double square bracket
        // pw.format("\u29d9");         // right wiggly fence
        // pw.format("\u23AB");         // curved top-half bracket
        // pw.format("\u2224");         // not divide
        // pw.format("\u23A4");         // top-half bracket
        // pw.format("\u2309");         // top-half bracket
        // pw.format("\u2998");         // turtoise bracket
        break;
      case CavwayConst.FLAG_BACKSIGHT:
        // pw.format("\u298C"); // underlined square bracket
        // pw.format("]\u1AB3");  // combining down arrow
        pw.format("]\u036e");  // combining V
        // pw.format("\u02FF");   // lower backarrow
        // pw.format("\u2345");   // mid arrow
        // pw.format("]\uFE26");  // combining top line
        // pw.format("]\u08f7");  // combining left arrow - no good
        break;
      case CavwayConst.FLAG_GENERIC:
        // pw.format("\u298E");     // lower tick square bracket
        pw.format("]\u2DEA");       // combining o
        // pw.format("\u061E");     // three dots
        // pw.format("]\u02D6");
        // pw.format("]\u2092");
        // pw.format("]\u1ddf");       // combining M
        // pw.format("]\u2DE8");       // combining cyrillic M
        break;
      default:
        pw.format("]");
        break;
    }
    if ( isNone() ) {
      pw.format( "x");       // section symbol: 'x'
    } else if ( isNoPlan() ) {
      pw.format( "\u00A7");       // section symbol
    } else if ( isNoProfile() ) {
      pw.format( "_");            // low_line: underscore
    } else if ( isDuplicate() ) {
      pw.format( "\u00B2" );     // superscript 2
    } else if ( isSurface() ) {
      pw.format( "\u00F7" );     // division sign
    // } else if ( isCommented() ) { // commented = gray background
    //   pw.format( "^" );
    } else if ( isBackshot() ) {
      pw.format( "\u266D" );
    }

    if ( mWithPhoto ) { pw.format("#"); }
  }

  /** write the comment 
   * @param pw   output writer
   */
  private void formatComment( PrintWriter pw )
  {
    if ( TDString.isNullOrEmpty( mComment ) ) return;
    pw.format(" %s", mComment);
  }

  /** @return the unit vector aligned with this block
   */
  TDVector getUnitVector() { return new TDVector( mBearing * TDMath.DEG2RAD, mClino * TDMath.DEG2RAD ); }

  public double relativeSquareDistance( DBlock blk ) 
  {
    double z = mLength * TDMath.sind( mClino ) - blk.mLength * TDMath.sind( blk.mClino );
    double h1 =     mLength * TDMath.cosd(     mClino );
    double h2 = blk.mLength * TDMath.cosd( blk.mClino );
    double x = h1 * TDMath.cosd( mBearing ) - h2 * TDMath.cosd( blk.mBearing );
    double y = h1 * TDMath.sind( mBearing ) - h2 * TDMath.sind( blk.mBearing );
    return x*x + y*y + z*z;
  }

  /** check if this shot is a splay backsight check for a leg
   * @param b    leg shot
   * @param skip forse set fail to false (the shot may not  be a splay)
   */ 
  boolean doBacksightSplayCheck( DBlock b, boolean skip ) 
  {
    // setBackSplay();
    if ( ! TDSetting.mBacksightSplay ) {
      mFailBacksplay = false;
    } else if ( b != null ) {
      float cc, sc, cb, sb;
      float alen = mLength;
      cc = TDMath.cosd( mClino );
      sc = TDMath.sind( mClino );
      cb = TDMath.cosd( mBearing ); 
      sb = TDMath.sind( mBearing ); 
      TDVector v1 = new TDVector( alen * cc * sb, alen * cc * cb, alen * sc );
      float blen = b.mLength;
      cc =   TDMath.cosd( b.mClino );
      sc = - TDMath.sind( b.mClino );
      cb = - TDMath.cosd( b.mBearing ); 
      sb = - TDMath.sind( b.mBearing ); 
      TDVector v2 = new TDVector( blen * cc * sb, blen * cc * cb, blen * sc );
      float d = (v1.minus(v2)).length();
      mFailBacksplay = ( d/alen + d/blen > 2 * TDSetting.mCloseDistance );
      // TDLog.v("Backsight splay check: " + mId + " fail " + mFailBacksplay + " D " + (d/alen + d/blen) + " thrs " + 2*TDSetting.mCloseDistance ); 
    }
    return mFailBacksplay;
  }

  /** update AMD from another block
   * @param b    data block
   */
  void updateAMD( DBlock b )
  {
    mAcceleration = b.mAcceleration;
    mMagnetic     = b.mMagnetic;
    mDip          = b.mDip;
  }

  // /** @return true if this block has same FROM and TO as the other block and bot stations are not empty
  //  * @param b other block
  //  */
  // boolean hasSameFromTo( DBlock b ) 
  // {
  //   if ( TDString.isNullOrEmpty( mFrom ) ) return false;
  //   if ( TDString.isNullOrEmpty( mTo   ) ) return false;
  //   return mFrom.equals( b.mFrom ) && mTo.equals( b.mTo );
  // }

  /** @return true if the data do not agree within tolerance
   * @param backward  whether to do the test with one data reversed
   */ 
  static boolean testBadSibling( double d0, double b0, double c0, double d1, double b1, double c1, boolean backward )
  {
    if ( Math.abs( d0 - d1 ) > (d0+d1)/2*TDSetting.mSiblingThrD ) { TDLog.v("bad D " + d0 + " " + d1 ); return true; }
    if ( backward ) {
      if ( Math.abs( c0 + c1 ) > TDSetting.mSiblingThrA ) { TDLog.v("bad C' " + c0 + " " + c1 ); return true; }
      b1 += 180; if (b1 > 360 ) b1 -= 360;
      double d = Math.abs( b0 - b1 );
      if ( d > TDSetting.mSiblingThrA && d < 360 - TDSetting.mSiblingThrA ) { TDLog.v("bad B' " + b0 + " " + b1 ); return true; }
    } else {
      if ( Math.abs( c0 - c1 ) > TDSetting.mSiblingThrA ) { TDLog.v("bad C' " + c0 + " " + c1 ); return true; }
      double d = Math.abs( b0 - b1 );
      if ( d > TDSetting.mSiblingThrA && d < 360 - TDSetting.mSiblingThrA ) { TDLog.v("bad B' " + b0 + " " + b1 ); return true; }
    }
    return false;
  }

  /** @return true if this shot and the given shot are bad siblings
   * @param blk the other shot
   */
  boolean testBadSibling( DBlock blk ) 
  {
    if ( blk == null || ! blk.isLeg() ) return false;
    if ( ! isLeg() ) return false;
    if ( mFrom.equals( blk.mFrom ) && mTo.equals( blk.mTo ) ) 
      return testBadSibling( mLength, mBearing, mClino, blk.mLength, blk.mBearing, blk.mClino, false );
    if ( mFrom.equals( blk.mTo ) && mTo.equals( blk.mFrom ) ) 
      return testBadSibling( mLength, mBearing, mClino, blk.mLength, blk.mBearing, blk.mClino, true );
    return false;
  }


}

