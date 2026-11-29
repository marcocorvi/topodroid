/* @file ParserCompass.java
 *
 * @author marco corvi
 * @date nov 2014
 *
 * @brief TopoDroid Compass parser
 *
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * ----------------------------------------------------------
 * This class has been chcaked with Clause using the Compass Format Specs retrieved 2026-11-21
 * Notes:
 *  - redundant backsights are on if FORMAT has 'B' or the column-label line lists AZM2
 *  - with apply_declination off, mDeclination is the last survey's value and applies to the whole file
 *  - flags: L -> duplicate, X -> surface; P and C are ignored
 */
package com.topodroid.inport;

import com.topodroid.util.TDMath;
import com.topodroid.util.TDLog;
import com.topodroid.util.TDio;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDAnalytics;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.ExtendType;
import com.topodroid.types.LegType;
import com.topodroid.TDX.TDAzimuth;
import com.topodroid.TDX.TopoDroidApp;
import com.topodroid.TDX.SurveyInfo;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.BufferedReader;
// import java.util.ArrayList;
// import java.util.Stack;
import java.util.Locale;
import java.util.regex.Pattern;
// import java.util.regex.Matcher;

class ParserCompass extends ImportParser
{
  private boolean mLrud;
  private boolean mOnlyShot = false;
  private boolean mLegFirst;
  private static final Pattern mPatternSS = Pattern.compile( ".+ss\\d+$" ); // pattern for TopoDroid old Compass exports 

  private float mCorLen  = 0;
  private float mCorBer  = 0;
  private float mCorCln  = 0;
  private float mCorBBer = 0;
  private float mCorBCln = 0;
  private boolean mRedundantBacksight = false;
  private boolean mAtTo = false;

  /** Compass parser
   * @param filename name of the file to parse
   * @param apply_declination whether to apply declination correction
   */
  ParserCompass( InputStreamReader isr, String filename, boolean apply_declination, boolean lrud, boolean leg_first ) throws ParserException
  {
    super( apply_declination );
    TopoDroidApp.updateAnalytic( TDAnalytics.IMPORT_DAT );
    if ( mApplyDeclination ) mDeclination = 0.0f;
    TDLog.v( "Parser Compass <" + filename + "> apply-declination " + apply_declination );
    // mName = survey name is read from the file
    mLrud     = lrud;
    mLegFirst = leg_first;
    readFile( isr, filename );
    checkValid();
    if ( mApplyDeclination && mDeclination < SurveyInfo.DECLINATION_MAX ) {
      mDeclination = 0.0f; // set declination to 0 because it has been already applied
    }
  }

  private boolean isC( String flag ) { return  ( flag != null && flag.indexOf('C') >= 0 ); }

  private boolean isNoPlot( String flag ) { return  ( flag != null && flag.indexOf('P') >= 0 ); }

  private boolean isDuplicate( String flag ) { return  ( flag != null && flag.indexOf('L') >= 0 ); }

  private boolean isSurface( String flag ) { return ( flag != null && flag.indexOf('X') >= 0 ); }

  private boolean isSplay( String flag ) { return ( flag != null && flag.indexOf('S') >= 0 ); }

  // compass has no flag for backshot, therefore this is always false
  private boolean isBackshot( String flag ) { return false; }

  private void handleFormat( String format )
  {
    int len = format.length();
    if ( len != 11 && len != 12 && len != 13 && len != 15 ) return;
    int kb = ( len == 15 )? 13 : 11;                       // backsight flag index
    if ( len >= 12 ) mRedundantBacksight = ( format.charAt( kb ) == 'B' );
    if ( len >= 13 ) mAtTo               = ( format.charAt( kb+1 ) == 'T' );
  }

  private void resetState()
  {
    mCorLen  = 0;  mCorBer  = 0;  mCorCln  = 0;
    mCorBBer = 0;  mCorBCln = 0;
    mRedundantBacksight = false;
    mAtTo = false;
    mDeclination = 0.0f;
  }

  /** read input file
   * @param isr input stream reader
   * @param filename input filename
   * @note if the declination is set it is added to the azimuths
   */
  private void readFile( InputStreamReader isr, String filename ) throws ParserException
  {
    // lengths in meters
    // angles  in degrees
    String the_date = null;
    boolean in_shot = false;
    float mLength, mBearing, mClino, mLeft, mUp, mDown, mRight;
    String mFlag=null, mComment=null, mFrom=null, mTo=null;

    mTitle = "";
    BufferedReader br = TDio.getBufferedReader( isr, filename );
    String line = "";
    try {
      line = nextLine( br );
      while ( line != null ) {
        line = line.trim();
        // TDLog.v( line );
        if ( line.startsWith("SURVEY NAME") ) {
          in_shot = false;
          if ( mName == null ) {
            int pos = line.indexOf( ':' );
            if ( pos >= 0 ) {
              mName = line.substring( pos+1 ).trim();
            }
          }
          resetState();
        } else if ( line.startsWith("SURVEY DATE") ) {
          String[] vals = splitLine(line); // line.split( "\\s+" );
          if ( vals.length > 4 ) {
            if ( the_date == null ) {
              try {
                int year = Integer.parseInt( vals[4] ); 
                if ( year < 50 ) { year += 2000; }
                else if ( year < 100 ) { year += 1900; }
                int month = Integer.parseInt( vals[2] );
                int day   = Integer.parseInt( vals[3] );
                if ( month > 0 && month <= 12 && day > 0 && day <= 31 ) {
                  the_date = String.format(Locale.US, "%04d.%02d.%02d", year, month, day );
                }
              } catch ( NumberFormatException e ) {
                TDLog.e("Non-integer date value");
              }
            }
            if ( mTitle.isEmpty() ) {
              int com = line.indexOf("COMMENT:");
              if ( com >= 0 ) mTitle = line.substring( com+8 ).trim();
            }
          }
        } else if ( line.startsWith("SURVEY TEAM") ) {
          String team = nextLine( br );
          if ( team != null && mTeam.length() == 0 ) {
            mTeam = team.trim();
          }
        } else if ( line.startsWith("DECLINATION") ) {
          in_shot = true;
          String[] vals = splitLine(line); // line.split( "\\s+" );
          if ( vals.length > 1 ) {
            mDeclination = parseAngle( vals[1] );
            // TDLog.v("Declination " + mDeclination );
            int k = 2;
            while ( vals.length > k+1 ) {
              if ( vals[k].equals("FORMAT:") ) {
                handleFormat( vals[k+1] );
                k += 2;
                // TODO handle format
              } else if ( vals[k].equals("CORRECTIONS:") && k+3 < vals.length ) {
                mCorBer = parseAngle( vals[k+1] ); // degrees
                mCorCln = parseAngle( vals[k+2] ); // degrees
                mCorLen = parseDimension( vals[k+3] );
                k += 4;
              } else if ( vals[k].equals("CORRECTIONS2:") && k+2 < vals.length ) {
                mCorBBer = parseAngle( vals[k+1] );
                mCorBCln = parseAngle( vals[k+2] );
                k += 3;
              } else {
                ++k;
              }
            }
          }
        } else if ( in_shot && line.length() > 8 ) {
          String[] vals = splitLine(line);
          int k = 0;
          int kmax = vals.length;
          if ( vals[0].equals("FROM") ) {
            // column-label line: the survey has redundant backsights if it lists AZM2
            for ( int j = 1; j < kmax; ++j ) {
              if ( vals[j].equals("AZM2") ) { mRedundantBacksight = true; break; }
            }
          } else if ( kmax >= 9 && isShotLine( vals ) ) {
            mBearing = -999;
            mClino   = -999;
            mLength = -1;
            mLeft = mRight = mUp = mDown = -1;

            mFrom = vals[k]; ++k;
            mTo   = vals[k]; ++k;
            if ( mTo.startsWith(")") || mTo.endsWith(")") || mPatternSS.matcher( mTo ).matches() ) mTo=TDString.EMPTY;
            float vlen = parseDimension( vals[k++], mCorLen );
            float vber = parseAngle( vals[k++], mCorBer);
            float vcln = parseAngle( vals[k++], mCorCln );
            mLength  = vlen;
            mBearing = ( vber < -900 )? vber : TDMath.in360( vber );
            mClino   = vcln;
            mLeft  = parseDimension( vals[k++] );
            mUp    = parseDimension( vals[k++] );
            mDown  = parseDimension( vals[k++] );
            mRight = parseDimension( vals[k++] );
            mFlag = null;
            mComment = "";
            if ( mRedundantBacksight && k+1 < kmax && isFloat( vals[k] ) && isFloat( vals[k+1] ) ) {
              float b = parseAngle( vals[k++], mCorBBer );
              float c = parseAngle( vals[k++], mCorBCln );
              if ( b > -900 ) {
                float bb = TDMath.in360( b + 180 );
                if ( mBearing < -900 )                       mBearing = bb;
                else if ( Math.abs( mBearing - bb ) > 180 )  mBearing = TDMath.in360( ( mBearing + bb + 360 ) / 2 );
                else                                         mBearing = TDMath.in360( ( mBearing + bb ) / 2 );
              }
              if ( c > -900 ) {
                float bc = - c;
                mClino = ( mClino < -900 )? bc : ( mClino + bc ) / 2;
              }
            }
            if ( k < kmax ) {
              if ( vals[k].startsWith("#|") && vals[k].indexOf('#', 2) > 0 ) {
                int pos = vals[k].indexOf('#', 2);
                mFlag = vals[k].substring( 2, pos );
                String rest = vals[k].substring( pos+1 );
                ++k;
                mComment = ( rest + " " + TDUtil.concat( vals, k ) ).trim();
              } else {
                mComment = TDUtil.concat( vals, k );   // plain comment, or a '#' that is not a flag
              }
            }
            if ( mBearing < -900 ) mBearing = 0;
            if ( mClino   < -900 ) mClino   = 0;
            mBearing = checkApplyDeclination( mBearing, mDeclination );

            if ( ! mOnlyShot ) {
              // got shot+LRUD
              int extend = 0;
              if ( mLegFirst ) {
                extend = ( mBearing < 90 || mBearing > 270 )? 1 : -1;
                shots.add( new ParserShot( mFrom, mTo, mLength, mBearing, mClino, 0.0f,
                           extend, LegType.NORMAL, isDuplicate( mFlag ), isSurface(mFlag), isBackshot(mFlag), mComment ) );
              }
              if ( mLrud ) {
                String station = ( mAtTo && ! mTo.isEmpty() )? mTo : mFrom;
                if ( mLeft > 0 ) {
                  float ber = TDMath.in360( mBearing + 270 );
                  extend = ( TDSetting.mLRExtend )? (int)TDAzimuth.computeSplayExtend( ber ) : EXTEND_SPLAY;
                  // FIXME splays in the shots array to keep them interleaved with legs, but have leg flag 2
                  shots.add( new ParserShot( station, TDString.EMPTY, mLeft, ber, 0.0f, 0.0f, extend, LegType.XSPLAY, false, false, false, "" ) );
                }
                if ( mRight > 0 ) {
                  float ber = TDMath.in360( mBearing + 90 );
                  extend = ( TDSetting.mLRExtend )? (int)TDAzimuth.computeSplayExtend( ber ) : EXTEND_SPLAY;
                  shots.add( new ParserShot( station, TDString.EMPTY, mRight, ber, 0.0f, 0.0f, extend, LegType.XSPLAY, false, false, false, "" ) );
                }
                if ( mUp > 0 ) {
                  shots.add( new ParserShot( station, TDString.EMPTY, mUp, 0.0f, 90.0f, 0.0f, ExtendType.EXTEND_VERT, LegType.XSPLAY, false, false, false, "" ) );
                }
                if ( mDown > 0 ) {
                  shots.add( new ParserShot( station, TDString.EMPTY, mDown, 0.0f, -90.0f, 0.0f, ExtendType.EXTEND_VERT, LegType.XSPLAY, false, false, false, "" ) );
                }
              }
              if ( ! mLegFirst ) {
                extend = ( mBearing < 90 || mBearing > 270 )? 1 : -1;
                shots.add( new ParserShot( mFrom, mTo, mLength, mBearing, mClino, 0.0f,
                           extend, LegType.NORMAL, isDuplicate( mFlag ), isSurface(mFlag), isBackshot(mFlag), mComment ) );
              }
            } else { // got only shot
              int extend = ( mBearing < 90 || mBearing > 270 )? 1 : -1;
              shots.add( new ParserShot( mFrom, mTo, mLength, mBearing, mClino, 0.0f,
                               extend, LegType.NORMAL, isDuplicate( mFlag ), isSurface(mFlag), isBackshot(mFlag), mComment ) );
            }
          } else {
            TDLog.e( "Compass: skipped line " + mLineCnt + ": " + line );
          }
        }
        // line = nextLine( br );
        line = br.readLine();            // null at EOF
        if ( line != null ) {
          ++mLineCnt;
          if ( line.indexOf('\f') >= 0 ) in_shot = false;
        }
      }
    } catch ( IOException e ) {
      // TODO
      TDLog.e( "ERROR " + mLineCnt + ": " + line );
      throw new ParserException();
    }
    if ( the_date != null ) mDate = the_date;
    // TDLog.Log( TDLog.LOG_THERION, "Parser Compass shots "+ shots.size() +" splays "+ splays.size()  );
    // TDLog.v( "Parser Compass shots "+ shots.size() + " splays "+ splays.size() );
  }

  private static float parseDimension( String val ) { return parseDimension( val, 0 ); }

  private static float parseDimension( String val, float cor )
  {
    try {
      float f = Float.parseFloat( val );
      if ( isNumber(f) ) return f * TDUtil.FT2M + cor;
    } catch ( NumberFormatException e ) { }
    return 0;
  }

  private static float parseAngle( String val ) 
  {
    try {
      float f = Float.parseFloat( val );
      if ( isAngle(f) ) return f;
    } catch ( NumberFormatException e ) { }
    return 0;
  }

  private static float parseAngle( String val, float cor ) 
  {
    try {
      float f = Float.parseFloat( val );
      if ( isAngle(f) && f > -900 ) return f + cor;
    } catch ( NumberFormatException e ) { }
    return -999;
  }

  private static boolean isAngle( float x ) 
  {
    return isNumber(x) && Math.abs(x) < 1000;
  }
 
  /** length, bearing, inclination, left, up, down, right must all be numbers */
  private static boolean isShotLine( String[] vals )
  {
    if ( vals.length < 9 ) return false;
    for ( int j = 2; j < 9; ++j ) if ( ! isFloat( vals[j] ) ) return false;
    return true;
  }


  // int parseExtend( String extend, int old_extend )
  // {
  //   // skip: hide, start
  //   if ( extend.equals("hide") || extend.equals("start") ) {
  //     return old_extend;
  //   }
  //   if ( extend.equals("left") || extend.equals("reverse") ) {
  //     return ExtendType.EXTEND_LEFT;
  //   } 
  //   if ( extend.startsWith("vert") ) {
  //     return ExtendType.EXTEND_VERT;
  //   }
  //   if ( extend.startsWith("ignore") ) {
  //     return ExtendType.EXTEND_IGNORE;
  //   }
  //   // if ( extend.equals("right") || extend.equals("normal") ) {
  //   //   return ExtendType.EXTEND_RIGHT;
  //   // } 
  //   return ExtendType.EXTEND_RIGHT;
  // }
}
