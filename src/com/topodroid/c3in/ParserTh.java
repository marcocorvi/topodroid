/** @file ParserTh.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief Cave3D therion file parser and model
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 * mod HB_conv
 * FIXME should be inport/ParserTh instead of this
 */
package com.topodroid.c3in;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDLock;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDString;
import com.topodroid.util.TDVersion;
import com.topodroid.c3db.DataHelper;
import com.topodroid.c3db.SurveyFixed;
import com.topodroid.c3db.SurveyInfo;
import com.topodroid.c3db.DBlock;
import com.topodroid.io.th.ThStatus;
import com.topodroid.dem.DEMsurface;
import com.topodroid.mag.Geodetic;
import com.topodroid.mag.MagElement;
import com.topodroid.mag.WorldMagneticModel;
import com.topodroid.math.Vector3D;
import com.topodroid.TDX.TopoGL;
import com.topodroid.TDX.TglParser;
import com.topodroid.TDX.TglColor;
import com.topodroid.TDX.Cave3DCS;
import com.topodroid.TDX.Cave3DShot;
import com.topodroid.TDX.Cave3DStation;
import com.topodroid.TDX.Cave3DSurvey;
import com.topodroid.TDX.Cave3DFix;
// import com.topodroid.TDX.Cave3DXSection;
import com.topodroid.TDX.TDToast;
import com.topodroid.TDX.TDInstance;
import com.topodroid.TDX.PhotoInfo;
import com.topodroid.TDX.TopoDroidApp;
import com.topodroid.TDX.R;


import java.io.File; // DB FILE
import java.io.IOException;
// import java.io.FileReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.StringWriter;
import java.io.PrintWriter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.Calendar;
import java.util.GregorianCalendar;

public class ParserTh extends TglParser
{
  public static final int SUCCESS       =  0;
  public static final int ERR_NO_DB     = -1;
  public static final int ERR_NO_SURVEY = -2;
  public static final int ERR_NO_FILE   = -3;
  public static final int ERR_NO_SHOTS  = -4;

  public static final int TH       = 1;
  public static final int THCONFIG = 2;
  public static final int TDCONFIG = 3; // only difference with THCONFIG is doSketches = true

  private static final int DIST = 0;
  private static final int AZI  = 1;
  private static final int INCL = 2;

  public ArrayList< String > mMarks;
  private ArrayList< GlPhotoInfo > mPhoto = null; // PHOTO-3D

  DataHelper mC3Data;

  private Cave3DCS cs0 = new Cave3DCS( ); // long-lat CS ?
  private Cave3DCS cs1 = null;  // custom CS

  private double tape, bearing, clino;

  private void resetDataValues()
  {
    tape = bearing = clino = -1000;
  }

  /** set a data value
   * @param type  value type
   * @param val  value
   * @param thStatus Thrion reading status
   */
  private void setDataValue( int type, double val, ThStatus thStatus )
  {
    switch ( type ) {
      case DIST:  
        tape = val * thStatus.units_len;
        break;
      case AZI:
        bearing = val * thStatus.units_ber;
        if ( bearing < 0 ) bearing += 360; // FIXME allow negative azimuth
        break;
      case INCL:
        clino = val * thStatus.units_cln;
        break;
    }
  }

  /** handle the command "mark"
   */
  private void processMarks()
  {
    for ( String mark : mMarks ) {
      String[] vals = mark.split(" ");
      int len = vals.length;
      len = TDString.prevIndex( vals, len );
      if ( len > 0 ) { // 0 must be "mark"
        int flag = parseStationType( vals[len] );
        int idx = TDString.nextIndex( vals, -1 );
        while ( idx < len && vals[idx].equals("mark") ) idx = TDString.nextIndex( vals, idx );
        while ( idx < len ) {
          Cave3DStation st = getStation( vals[idx] );
          if ( st != null ) st.setFlag( flag );
          idx = TDString.nextIndex( vals, idx );
        }
      }
    }
  }

  /** @return int-flag parsed from a string
   * @param str station flag
   */
  private int parseStationType( String str ) // parse Therion flag name
  {
    if ( str.equals( "fixed" ) ) {
      return Cave3DStation.FLAG_PAINTED;
    } else if ( str.equals( "painted" ) ) {
      return Cave3DStation.FLAG_PAINTED;
    }
    return Cave3DStation.FLAG_NONE;
  }

  // FIXME isr not used
  /** cstr - parse a single survey from the database
   * @param app        the 3D activity
   * @param isr        input stream (not used)
   * @param surveyname survey name
   * @param base       database folder base
   */
  public ParserTh( TopoGL app, InputStreamReader isr, String surveyname, String base ) throws ParserException
  {
    super( app, surveyname );
    mMarks = new ArrayList< String >();

    String path = base + "/distox14.sqlite";
    // TDLog.v( "Th parser DB " + path + " survey " + surveyname );
    mC3Data = new DataHelper( app, path, TDVersion.DATABASE_VERSION );

    StringWriter sw = new StringWriter();
    PrintWriter  pw = new PrintWriter( sw );
    pw.printf( String.format( mApp.getResources().getString( R.string.read_survey ), surveyname ) );

    int color = TglColor.getSurveyColor( );
    TDLock.waitSurveyLock( surveyname );
    int res = readSurvey( surveyname, "", false, 0, color, pw );
    if ( sw != null ) TDToast.make( sw.toString() );

    if ( res == SUCCESS ) {
      List< PhotoInfo > photos = mC3Data.selectAllPlotPhotos( TDInstance.sid, 0L ); // PHOTO-3D
      TDLog.v("Plot photos " + ( (photos == null)? "null " : photos.size() ) );
      for ( PhotoInfo photo : photos ) {
        float intercept = mC3Data.selectPlotIntercept( photo.getItemId(), TDInstance.sid );
        // item ID   = xsection plot ID
        // item name = xsection plot name
        TDLog.v("Photo: photoId " + photo.getId() + " title " + photo.getTitle() + " reftype " + photo.getRefType() + " item " + photo.getItemName() + " item ID " + photo.getItemId() + " intercept "+ intercept );
        GlPhotoInfo photo_info = new GlPhotoInfo( photo.getId(), photo.getFilename(), photo.getItemId(), intercept );
        mC3Data.selectPhotoStations( TDInstance.sid, photo.getItemId(), photo_info );
        TDLog.v("       photoId " + photo.getId() + " item ID " + photo.getItemId() + " stations " + photo_info.from + " " + photo_info.to + " intercept "+ intercept + " file " + photo.getFilename() );
        if ( mPhoto == null ) mPhoto = new ArrayList< GlPhotoInfo >();
        mPhoto.add( photo_info );
      }
      TDLog.v("Th Parser: plot photo-infos " + ( (mPhoto == null)? "null " : mPhoto.size() ) );
      processShots( surveyname );
      setShotSurveys();
      setSplaySurveys();
      setStationDepths();
      processMarks();
      // TDLog.v( "Th read survey " + surveyname );
    }
   TDLock.releaseSurveyLock( surveyname );
  }

  /** cstr - parse a Therion file
   * @param app      the 3D activity
   * @param isr      input stream 
   * @param filename input file path
   * @param type     not used
   */
  public ParserTh( TopoGL app, InputStreamReader isr, String filename, int type ) throws ParserException
  {
    super( app, filename );

    // TDLog.v( "Th parser, file: " + filename + " type " + type );
    mMarks = new ArrayList< String >();
    int pos = filename.indexOf("thconfig");
    if ( pos >= 0 ) {
      String path = filename.substring(0, pos) + "/distox14.sqlite";
      // TDLog.v( "Th DB " + path );
      mC3Data = new DataHelper( app, path, TDVersion.DATABASE_VERSION );
    } else {
      mC3Data = null;
    }
    // clearData();

    StringWriter sw = new StringWriter();
    PrintWriter  pw = new PrintWriter( sw );
    pw.printf("Read file " + filename + "\n");
    // TDLog.v("TH parser Read file " + filename );
    int res = readFile( isr, filename, "", false, 0.0f, 1.0, 1.0, 1.0, pw );
    // Toast.makeText( mApp, sw.toString(), Toast.LENGTH_LONG ).show();

    if ( res == SUCCESS ) {
      processShots( null );
      setShotSurveys();
      setSplaySurveys();
      setStationDepths();
      processMarks();

      // System.out.println("Shots    " + shots.size() );
      // System.out.println("Stations " + stations.size() );
      // System.out.println("Bounds N: " + nmin + " " + nmax );
      // System.out.println("       E: " + emin + " " + emax );
      // System.out.println("       Z: " + zmin + " " + zmax );
      // TDLog.v( "Th Shots    " + shots.size() );
      // TDLog.v( "Th Stations " + stations.size() );
      // TDLog.v( "Th Bounds N: " + nmin + " " + nmax );
      // TDLog.v( "       E: " + emin + " " + emax );
      // TDLog.v( "       Z: " + zmin + " " + zmax );
      // for ( Cave3DFix f : fixes ) {
      //   // TDLog.v( "fix " + f.name + " " + f.e + " " + f.n );
      // }
    } else {
      if ( sw != null ) TDToast.make( sw.toString() );
    }
  }

  /** read a survey from the database
   * @param surveyname    name of the survey
   * @param basepath      base folder pathname
   * @param usd           whether to use the given declination
   * @param sd            specified declination
   * @param color         survey color (only tdconfig)
   * @param pw            error message writer
   * @return success (0) or error code
   */
  private int readSurvey( String surveyname, String basepath, boolean usd, double sd, int color, PrintWriter pw ) // throws ParserException
  {
    if ( mC3Data == null ) {
      if ( pw != null ) pw.printf( mApp.getResources().getString( R.string.no_database ) );
      return ERR_NO_DB; 
    }

    // TDLog.v("TH read survey " + surveyname + " color " + color + " use decl " + usd + " survey decl " + sd );
    // Toast.makeText( mApp, "Reading " + surveyname, Toast.LENGTH_SHORT ).show();

    SurveyInfo info = mC3Data.getSurveyInfo( surveyname );
    if ( info == null ) {
      if ( pw != null ) pw.printf( String.format( mApp.getResources().getString( R.string.cno_survey ), surveyname ) );
      return ERR_NO_SURVEY;
    }
    info.color = color;
    long sid = info.id;

    List< DBlock > blks = mC3Data.getSurveyShots( sid, 0 );
    // TDLog.v("TH survey: shots " + blks.size() );
    if ( blks.size() == 0 ) {
      if ( pw != null ) pw.printf( String.format( mApp.getResources().getString( R.string.empty_survey ), surveyname ) );
      return ERR_NO_SHOTS;
    }

    boolean use_centerline_declination = false;
    double declination = 0.0f;
    int fix_year  = 0;
    int fix_month = 0;
    int fix_day   = 0;
    boolean compute_declination = false;
    if ( info.hasDeclination() ) {
      use_centerline_declination = true;
      declination = info.declination;
      TDLog.v("survey declination " + declination );
    } else if ( usd ) {
      declination = sd;
      TDLog.v("survey does not have declination: using " + declination );
    } else { // COMPUTE DECLINATION from date and fix
      fix_year  = TDUtil.dateParseYear( info.date ); // yyyy.mm.dd
      fix_month = TDUtil.dateParseMonth1( info.date ); // yyyy.mm.dd
      fix_day   = TDUtil.dateParseDay( info.date ); // yyyy.mm.dd
      compute_declination = true;
      TDLog.v("survey does not have declination: will compute");
    }

    // int[] survey_pos = new int[50]; // FIXME max 50 levels - UNUSED
    // int ks = 0;
    String path = basepath;
    // survey_pos[ks] = path.length();
    path = surveyname + "." + path;
    // ++ks;

    List< SurveyFixed > fixeds = mC3Data.getSurveyFixeds( sid );
    // TDLog.v("TH survey: fixed points " + fixeds.size() + " shots " + shots.size() + " splays " + splays.size() );

    if ( fixeds != null && fixeds.size() > 0 ) {
      double PI_180 = (Math.PI / 180);
      StringBuilder nocs = null;
      double conv = 0;
      for ( SurveyFixed fx : fixeds ) {
        // fx.log();
        String name = ThStatus.makeName( fx.station, path );
        double x0=0, y0=0, z0=0; // long-lat E,N,Z
        double x1=0, y1=0, z1=0; // CS1 E,N,Z

        // double a_lng = fx.mLongitude;
        double a_lat = fx.mLatitude;
        double a_ell = fx.mEllipAlt; // FIXME Therion altitude are geodetic not ellipsoidic
        // KML radius is already pre-multiplied by PI/180
        double s_radius = Geodetic.meridianRadiusExact( a_lat, a_ell );
        double e_radius = Geodetic.parallelRadiusExact( a_lat, a_ell );
 // FIXME_ELLIPSOID
        // double s_radius = Geodetic.meridianRadiusEllipsoid( a_lat, a_ell );
        // double e_radius = Geodetic.parallelRadiusEllipsoid( a_lat, a_ell );
        // TDLog.v("E radius " + e_radius + " S radius " + s_radius + " lon " + fx.mLongitude + " lat " + fx.mLatitude );

        // TODO use a_lng a_lat a_ell

        x0 = fx.mLongitude * e_radius;
        y0 = fx.mLatitude  * s_radius;
 // FIXME_ELLIPSOID
        // y0 = Geodetic.equatorialDistance( fx.mLatitude );
        z0 = fx.mGeoidAlt; // 20221201 use geoid altitude
        // TDLog.v( "Th fix Long-Lat " + x0 + " " + y0 + " " + z0 + " cs1 <" + ((fx.mCsName!=null)?fx.mCsName:"null") + ">" );
        if ( mOrigin == null ) {
          // TDLog.v( "Th fix origin " + name + " " + x0 + " " + y0 + " " + z0 );
          if ( fx.hasCS() ) {
            cs1 = new Cave3DCS( fx.mCsName );
            x1 = fx.mCsLongitude;
            y1 = fx.mCsLatitude;
            z1 = fx.mCsGeoidAlt;
            // TDLog.v( "Th fix " + name + " CS1 " + fx.mCsName + " " + x1 + " " + y1 + " " + z1 + " conv " + conv );
            conv = fx.mConvergence;
            mOrigin = new Cave3DFix( name, x1, y1, z1, cs1, fx.mLongitude, fx.mLatitude, fx.mEllipAlt /*, fx.mGeoidAlt */, fx.mToUnits, fx.mToVUnits, fx.mConvergence, true );
	    fixes.add( mOrigin );
          } else {
            // TDLog.v( "Th origin CS0 " + x0 + " " + y0 + " " + z0 );
            mOrigin = new Cave3DFix( name, x0, y0, z0, cs0, fx.mLongitude, fx.mLatitude, fx.mEllipAlt /*, fx.mGeoidAlt */, 1, 1, 0.0, true ); // M_TO_UNITS = 1 - zero convergence
	    fixes.add( mOrigin );
          }
        } else {
          // TDLog.v( "TH survey: fix " + name + " with " + x0 + " " + y0 + " " + z0 + " cs1 " + ((fx.mCsName!=null)?fx.mCsName:"null") );
          if ( cs1 != null ) {
            if ( cs1.equals( fx.mCsName ) ) {
              x1 = fx.mCsLongitude;
              y1 = fx.mCsLatitude;
              z1 = fx.mCsGeoidAlt;
              conv = fx.mConvergence;
              // TDLog.v( "Th fix relative fix " + name + " using " + cs1.name + " " + x1 + " " + y1 + " " + z1 );
	      fixes.add( new Cave3DFix( name, x1, y1, z1, cs1, fx.mLongitude, fx.mLatitude, fx.mEllipAlt /*, fx.mGeoidAlt */, fx.mToUnits, fx.mToVUnits, fx.mConvergence, true ) );
            } else {
              if ( nocs == null ) {
                nocs = new StringBuilder();
              } else { 
                nocs.append(", ");
              }
              nocs.append( name );
            }
          } else {
            double yy = mOrigin.latToNorth( fx.mLatitude, fx.mEllipAlt ); // north diff to the origin
            double xx = mOrigin.lngToEast( fx.mLongitude, fx.mLatitude, fx.mEllipAlt, yy-mOrigin.y );
            // TDLog.v( "  relative to origin: " + xx + " " + yy + " " + z0 );
            fixes.add( new Cave3DFix( name, xx, yy, z0, cs0, fx.mLongitude, fx.mLatitude, fx.mEllipAlt /*, fx.mGeoidAlt */, 1, 1, 0.0, true ) ); // M_TO_UNITS = 1 - zero convergence
          }
        }
        if ( compute_declination && fix_year > 0 ) { // COMPUTE DECLINATION USING THE survey date and the fix coords
          WorldMagneticModel wmm = new WorldMagneticModel( mApp );
          MagElement elem = wmm.computeMagElement( fx.mLatitude, fx.mLongitude, fx.mEllipAlt, fix_year, fix_month, fix_day );
          if ( elem != null ) { // null if the date is before the oldest magnetic model (2000) (a. pologea)
            declination = elem.Decl;
            TDLog.v("survey computed declination " + declination );
          } else {
            declination = 0;
            TDLog.e("survey date " + fix_year + " out of the magnetic models: declination not computed, using 0" );
          }
          TDLog.v("survey computed declination " + declination );
          compute_declination = false;
        }
      }
      // declination -= conv; // correct declination with -convergence // HB_conv
      if ( nocs != null ) {
        TDLog.e("Fix points without CS <" + cs1.name + ">: " + nocs.toString() );
        TDToast.makeWarn( String.format( TDInstance.getResourceString( R.string.error_fixes_nocs ), cs1.name, nocs.toString() ) );
      }
    }

    for ( DBlock blk : blks ) {
      if ( blk.mFrom.length() > 0 ) {
        double ber = blk.mBearing + declination; // apply declination
        if ( ber >= 360 ) ber -= 360; else if ( ber < 0 ) ber += 360;
        String from = ThStatus.makeName( blk.mFrom, path );
        if ( blk.mTo.length() > 0 ) {
          String to = ThStatus.makeName( blk.mTo, path );
          shots.add( new Cave3DShot( from, to, blk.mLength, ber, blk.mClino, blk.mFlag, blk.mMillis, color ) );
        } else {
          if ( mSplayUse > SPLAY_USE_SKIP ) {
            splays.add( new Cave3DShot( from, null, blk.mLength, ber, blk.mClino, blk.mFlag, blk.mMillis, color ) );
          }
        }
      } else if ( blk.mTo.length() > 0 ) {
        if ( mSplayUse > SPLAY_USE_SKIP ) {
          String to = ThStatus.makeName( blk.mTo, path );
          double ber = 180 + blk.mBearing + declination;
          if ( ber >= 360 ) ber -= 360;
          splays.add( new Cave3DShot( to, null, blk.mLength, ber, -blk.mClino, blk.mFlag, blk.mMillis, color ) );
        }
      }
    }
    // TDLog.v("TH survey: added blocks, shots " + shots.size() + " splays " + splays.size() );

    // TDLog.v("Th fixes " + fixes.size() );
    return SUCCESS;
  } // readSurvey

  private int valueType( String s )
  {
    if ( s.equals("length") || s.equals("tape") ) return DIST;
    if ( s.equals("compass") || s.equals("azimuth") || s.equals("bearing") ) return AZI; // (a. pologea) add bearing and gradient
    if ( s.equals("clino") || s.startsWith("incl") || s.equals("gradient") ) return INCL;
    return -1;
  }
  
  /** read input file
   * @param usd   whether to use given (survey) declination
   * @param sd    declination value
   * @param ul units of length (as multiple of 1 degree)
   * @param ub units of bearing (as multiple of 1 degree)
   * @param uc units of clino
   * @return success (0) or error code
   */
  private int readFile( InputStreamReader isr, String filename, String basepath,
                        boolean usd, double sd,
                        double ul, double ub, double uc, PrintWriter pw )
                  throws ParserException
  {
    // if ( ! checkPath( filename ) ) {
    //   if ( pw != null ) pw.printf( String.format( mApp.getResources().getString( R.string.no_file ), filename ) );
    //   return ERR_NO_FILE;
    // }

    // Toast.makeText( mApp, "Reading " + filename, Toast.LENGTH_SHORT ).show();
    if ( isr == null ) {
      TDLog.e("Parser Therion: null input stream reader");
      return ERR_NO_FILE;
    }

    int type0=-1, type1=-1, type2=-1; // types of data values

    String surveyname = "--";
    String path = basepath;
    // TDLog.v( "Th parser: basepath <" + basepath + "> filename <" + filename + "> use decl " + usd + " survey decl " + sd );
    Cave3DCS cs = null;
    ThStatus thStatus = new ThStatus( ul, ub, uc );
    int[] survey_pos = new int[50]; // FIXME max 50 levels
    int ks = 0;
    boolean use_centerline_declination = false;
    boolean use_survey_declination = usd;
    double centerline_declination = 0.0f;
    double survey_declination = sd;
    double units_grid = 1; // default units meter
    int grid_flip = ThStatus.FLIP_NONE;
    int flags = 0;
    long millis = 0;
    float leg_length = 0;

    int nr_leg    = 0;
    int nr_splay  = 0;

    int fix_year  = 0;
    int fix_month = 0;
    int fix_day   = 0;
    double computed_declination = 0;

    try {
      String dirname = "./";  // dirname has the trailing '/'
      int i = filename.lastIndexOf('/');
      if ( i > 0 ) dirname = filename.substring(0, i+1);
      // TDLog.v( "TH reading file " + filename + " dir " + dirname );

      // FileReader fr = new FileReader( filename );
      BufferedReader br = new BufferedReader( isr );
      linenr = 0;
      for ( String line = nextLine( br ); line != null; line = nextLine( br ) ) {
        int pos = line.indexOf( '#' );
        if ( pos >= 0 ) {
          line = line.substring( 0, pos );
        }
        if ( line.length() > 0 ) {
          String[] vals = TDString.splitOnStrings( line ); // splitLine( line );
          // TDLog.v( "[" + vals.length + "] >>" + line + "<< IN " + thStatus.in_survey + "/" + thStatus.in_centerline + "/" + thStatus.in_map + "/" + thStatus.in_surface );
          // for (int j=0; j<vals.length; ++j ) TDLog.v( "    " + vals[j] );

          if ( vals.length > 0 ) {
            int idx = TDString.nextIndex( vals, -1 );
            String cmd = vals[idx];
            if ( cmd.equals("survey") ) {
              idx = TDString.nextIndex( vals, idx );
              if ( idx < vals.length ) {
                surveyname = vals[idx];
                survey_pos[ks] = vals[idx].length() + 1; // path.length();
                path = vals[idx] + "." + path;
                // TDLog.v( "Th survey " + path );
                ++ks;
                thStatus.in_survey = true;
              }
            } else if ( thStatus.in_map ) {
              if ( cmd.equals("endmap") ) {
                thStatus.in_map = false;
              }
            } else if ( thStatus.in_centerline ) {
              if ( cmd.equals("endcenterline") ) {
                thStatus.in_centerline = false;
                use_centerline_declination = false;
                centerline_declination = 0.0f;
                thStatus.units_len = ul; // units are local to the centerline (a. pologea)
                thStatus.units_ber = ub;
                thStatus.units_cln = uc;
              } else if ( cmd.equals("date") ) {
                if ( (idx = TDString.nextIndex( vals, idx )) < vals.length ) {
                  String date = vals[idx];
                  if ( date.length() >= 10 ) {
                    fix_year = Integer.parseInt( date.substring( 0, 4 ) );
                    String m = date.substring(5,7);
                    String d = date.substring(8,10);
                    fix_month = (m.charAt(0)-'0')*10 + (m.charAt(1)-'0'); // MAG counts months from 1=Jan
                    fix_day   = (d.charAt(0)-'0')*10 + (d.charAt(1)-'0');
                    Calendar cal = new GregorianCalendar( fix_year, fix_month, fix_day );
                    millis = cal.get( Calendar.MILLISECOND );
                    // decimal_year = TDUtil.toDecimalYear( fix_year, fix_month, fix_day );
                  } else {
                    fix_year = 0;
                    // decimal_year = 0;
                  }
                }
              } else if ( cmd.equals("flags") ) { 
                flags = thStatus.handleFlags( vals, idx, flags );
              } else if ( cmd.equals("team") ) { // skip
              } else if ( cmd.equals("extend") ) { // skip
              } else if ( cmd.equals("declination") ) { 
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  try {
                    double decl = Double.parseDouble( vals[idx] );
                    use_centerline_declination = true;
                    centerline_declination = decl;
                    TDLog.v("centerline has declination " + centerline_declination );
                  } catch ( NumberFormatException e ) {
                    use_centerline_declination = false;
                    TDLog.e( "Th Number error: centerline declination number format exception" );
                  }
                }
              } else if ( cmd.equals("station") ) {
                // TODO
              } else if ( cmd.equals("mark") ) {
                mMarks.add( line );
              } else if ( cmd.equals("data") ) {
                thStatus.in_data = ThStatus.DATA_NONE;
                // data normal from to length compass clino ...
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  if ( vals[idx].equals("normal") ) {
                    type0 = type1 = type2 = -1;
                    idx = TDString.nextIndex( vals, idx );
                    if ( ! (idx < vals.length && vals[idx].equals("from") ) ) {
                      TDLog.e("Th parser: not 'data normal from ...' " );
                    } else {
                      idx = TDString.nextIndex( vals, idx );
                      if ( ! (idx < vals.length && vals[idx].equals("to") ) ) {
                        TDLog.e("Th parser: not 'data normal from to ...' " );
                      } else {
                        idx = TDString.nextIndex( vals, idx );
                        if ( idx < vals.length ) type0 = valueType( vals[idx] );
                        idx = TDString.nextIndex( vals, idx );
                        if ( idx < vals.length ) type1 = valueType( vals[idx] );
                        idx = TDString.nextIndex( vals, idx );
                        if ( idx < vals.length ) type2 = valueType( vals[idx] );
                      }
                    }
                    if ( type0 >= 0 && type1 >= 0 && type2 >= 0 ){
                      thStatus.in_data = ThStatus.DATA_NORMAL;
                    }
                  } else if ( vals[idx].equals("dimension") ) {
                    thStatus.in_data = ThStatus.DATA_DIMENSION;
                  } else {
                    // TODO
                  }
                }
              } else if ( cmd.equals("units") ) {
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  // parse "units" command
                  boolean isLength  = false;
                  boolean isBearing = false;
                  boolean isClino   = false;
                  double factor = 1;
                  for ( ; idx < vals.length; ++idx ) {
                    if ( vals[idx].equals("length") || vals[idx].equals("tape") ) { 
                      isLength = true;
                    } else if ( vals[idx].equals("compass") || vals[idx].equals("bearing") ) { 
                      isBearing = true;
                    } else if ( vals[idx].equals("clino") || vals[idx].equals("gradient") ) {
                      isClino = true;
                    } else if ( vals[idx].equals("m") || vals[idx].startsWith("meter") || vals[idx].startsWith("metre") ) {
                      // if ( isLength ) ul = factor;
                      if ( isLength ) thStatus.units_len = factor;
                    } else if ( vals[idx].equals("cm") || vals[idx].startsWith("centimeter") ) {
                      if ( isLength ) thStatus.units_len = factor/100;
                    } else if ( vals[idx].startsWith("feet") || vals[idx].equals("ft") ) {
                      if ( isLength ) thStatus.units_len = factor * TDUtil.FT2M;
                    } else if ( vals[idx].startsWith("yard") || vals[idx].equals("yd") ) {
                      if ( isLength ) thStatus.units_len = factor * TDUtil.YD2M;
                    } else if ( vals[idx].startsWith("degree") ) {
                      if ( isBearing ) thStatus.units_ber = factor;
                      if ( isClino )   thStatus.units_cln = factor;
                    } else if ( vals[idx].startsWith("grad") ) {
                      if ( isBearing ) thStatus.units_ber = factor * TDUtil.GRAD2DEG;
                      if ( isClino )   thStatus.units_cln = factor * TDUtil.GRAD2DEG;
                    } else if ( vals[idx].length() > 0 ) {
                      try {
                        factor = Double.parseDouble( vals[idx] );
                      } catch ( NumberFormatException e ) { 
                        TDLog.e( "Th Number error " + e.getMessage() );
                      }
                    }
                  } 
                }
              } else if ( cmd.equals("cs") ) { // ***** fix station east north Z
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  cs = new Cave3DCS( vals[idx] );
                }
              } else if ( cmd.equals("fix") ) { // ***** fix station east north Z
                Cave3DFix fix = thStatus.handleFix( vals, idx, path, cs );
                if ( fix != null ) {
                  fixes.add( fix );
                  if ( ! ( use_survey_declination || use_centerline_declination ) ) {
                    if ( fix_year > 0 && fix.hasWGS84() ) { // COMPUTE DECLINATION
                      WorldMagneticModel wmm = new WorldMagneticModel( mApp );
                      MagElement elem = wmm.computeMagElement( fix.latitude, fix.longitude, fix.a_ellip, fix_year, fix_month, fix_day );
                      if ( elem != null ) { // null if the date is before the oldest magnetic model (2000) (a. pologea)
                        computed_declination = elem.Decl;
                        TDLog.v("fix has WGS84: computed declination " + computed_declination );
                      } else {
                        computed_declination = 0;
                        TDLog.e("date " + fix_year + " out of the magnetic models: declination not computed" );
                      }
                      TDLog.v("fix has WGS84: computed declination " + computed_declination );
                    }
                  }        
                }
              } else if ( vals.length >= 5 ) {
                if ( thStatus.in_data == ThStatus.DATA_NORMAL ) {
                  String from = vals[idx];
                  idx = TDString.nextIndex( vals, idx );
                  if ( idx < vals.length ) {
                    String to = vals[idx]; 
                    try {
                      resetDataValues();
                      idx = TDString.nextIndex( vals, idx );
                      if ( idx < vals.length ) {
                        setDataValue( type0, Double.parseDouble( vals[idx] ), thStatus );
                        idx = TDString.nextIndex( vals, idx );
                        if ( idx < vals.length ) {
                          setDataValue( type1, Double.parseDouble( vals[idx] ), thStatus );

                          idx = TDString.nextIndex( vals, idx );
                          if ( idx < vals.length ) {
                            setDataValue( type2, Double.parseDouble( vals[idx] ), thStatus );
                            if ( tape >= 0 && bearing >= 0 && clino > -999 ) {
                              if ( tape > 100 ) TDLog.e("Th parser bad shot " + from + " " + to + " " + tape );
                              // adjust declination
                              if ( use_centerline_declination ) {
                                bearing += centerline_declination;
                              } else if ( use_survey_declination ) {
                                bearing += survey_declination;
                              } else {
                                bearing += computed_declination;
                              }
                              
                              if ( thStatus.in_splay || to.equals("-") || to.equals(".") || to.equals("_") ) { // add splay shot
                                if ( mSplayUse > SPLAY_USE_SKIP ) {
                                  from = ThStatus.makeName( from, path );
                                  to = null;
                                  splays.add( new Cave3DShot( from, to, tape, bearing, clino, flags, millis, mColor ) );
                                  ++nr_splay;
                                  // TDLog.v("Th parser add splay: " + from + " " + to + ": color " + mColor );
                                }
                              } else { // add leg shot
                                from = ThStatus.makeName( from, path );
                                to   = ThStatus.makeName( to, path );
                                shots.add( new Cave3DShot( from, to, tape, bearing, clino, flags, millis, mColor ) );
                                ++nr_leg;
                                leg_length += tape;
                                // TDLog.v("Th parser add shot: " + from + " " + to + ": color " + mColor );
                              }
                            } else {
                              TDLog.e("Th parser data error: " + tape + " " + bearing + " " + clino );
                            }
                          }
                        }
                      }
                    } catch ( NumberFormatException e ) {
                      TDLog.e("Th Shot data error: " + e.getMessage() );
                    }
                  }
                } else if ( thStatus.in_data == ThStatus.DATA_DIMENSION ) {
                  // TODO
                }
              }            
            } else if ( thStatus.in_surface ) {
              if ( cmd.equals("endsurface") ) {
                thStatus.in_surface = false;
              } else if ( cmd.equals("grid") ) {
                grid_flip = ThStatus.FLIP_NONE;
                units_grid = 1;
                mSurface = null;

                try {
                  double e1, n1, delta_e, delta_n;
                  int c1, c2;
                  // parse grid metadata
                  idx = TDString.nextIndex( vals, idx );
                  if ( idx < vals.length ) {
                    e1 = Double.parseDouble( vals[idx] );
                    idx = TDString.nextIndex( vals, idx );
                    if ( idx < vals.length ) {
                      n1 = Double.parseDouble( vals[idx] );
                      idx = TDString.nextIndex( vals, idx );
                      if ( idx < vals.length ) {
                        delta_e = Double.parseDouble( vals[idx] );
                        idx = TDString.nextIndex( vals, idx );
                        if ( idx < vals.length ) {
                          delta_n = Double.parseDouble( vals[idx] );
                          idx = TDString.nextIndex( vals, idx );
                          if ( idx < vals.length ) {
                            c1 = Integer.parseInt( vals[idx] );
                            idx = TDString.nextIndex( vals, idx );
                            if ( idx < vals.length ) {
                              c2 = Integer.parseInt( vals[idx] );
                              mSurface = new DEMsurface( e1, n1, delta_e, delta_n, c1, c2 );
                              // TDLog.v( "TH Surface " + e1 + "-" + n1 + " " + e2 + "-" + n2 + " " + c1 + "x" + c2);
                            }
                          }
                        }
                      }
                    }
                  }
                } catch ( NumberFormatException e ) {
                  TDLog.e( "Th surface grid metadata " + e.getMessage() );
                }
                // and read grid data
                if ( mSurface != null ) {
                  mSurface.readGridData( units_grid, grid_flip, br, filename );
                }
              } else if ( cmd.equals("grid-flip") ) {
                // TDLog.v("TH parse the flip-value" );
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  grid_flip = ThStatus.parseFlip( vals[idx] );
                }
              } else if ( cmd.equals("grid-units") ) {
                // TDLog.v("TH parse the grid-units" );
                try {
                  idx = TDString.nextIndex( vals, idx );
                  if ( idx < vals.length ) {
                    double value = Double.parseDouble( vals[idx] );
                    idx = TDString.nextIndex( vals, idx );
                    if ( idx < vals.length ) {
                      // FIXME TODO
                      // units_grid = parseUnits( value, vals[idx] );
                    }
                  }
                } catch ( NumberFormatException e ) {
                  TDLog.e( "Th surface grid units " + e.getMessage() );
                }
              }
            } else if ( cmd.equals("declination") ) {
              try {
                idx = TDString.nextIndex( vals, idx );
                if ( idx < vals.length ) {
                  use_survey_declination = true;
                  survey_declination = Double.parseDouble( vals[idx] );
                  TDLog.v( "survey has declination " + survey_declination ); 
                }
              } catch ( NumberFormatException e ) {
                use_survey_declination = false;
                TDLog.e( "Th survey declination " + e.getMessage() );
              }
            } else if ( cmd.equals("input") ) {
              idx = TDString.nextIndex( vals, idx );
              if ( idx < vals.length ) {
                filename = vals[idx];
                // TDLog.v( "TH input therion file " + filename );
                if ( filename.toLowerCase( Locale.getDefault() ).endsWith( ".th" ) ) {
                  String filepath = dirname + filename; // dirname + '/' + filename
                  InputStreamReader isr0 = new InputStreamReader( new FileInputStream( filepath ) );
                  int res = readFile( isr0, filepath, path,
                                   use_survey_declination, survey_declination,
                                   thStatus.units_len, thStatus.units_ber, thStatus.units_cln, pw );
                  if ( res != SUCCESS ) {
                    TDLog.e( "Th read file " + filename + " failed. Error code " + res );
                    TDToast.makeBad( TDInstance.formatString( R.string.error_file_read, filename ) );
                  }
                } else {
                  TDLog.e( "Th Input file <" + filename + "> has no .th extension");
                }
              }
            } else if ( cmd.equals("load") ) { // DATABASE SURVEY
              idx = TDString.nextIndex( vals, idx );
              if ( idx < vals.length ) {
                filename = vals[idx]; // survey name
                int color = 0;
                if ( (idx = TDString.nextIndex( vals, idx )) < vals.length && vals[idx].equals("-color") ) {
                  if ( (idx = TDString.nextIndex( vals, idx )) < vals.length ) color = 0xff000000 | Integer.parseInt( vals[idx] );
                  // TDLog.v("TH parser color " + color + " " + idx + ": " + vals[idx] );
                }
                // TDLog.v( "TH load survey " + filename + " color " + color );
                if ( mC3Data == null ) {
                  String base = null;
                  if ( dirname.toLowerCase( Locale.getDefault() ).endsWith( "tdconfig/" ) ) {
                    // base = dirname.replace( "tdconfig/", "" );
                    base = dirname.substring( 0, dirname.length()-9 );
                    i = base.lastIndexOf('/');
                    if ( i > 0 && i < base.length() ) base = base.substring(0, i+1);
                  } else {
                    base = dirname;
                  }
                  String db_path = base + "/distox14.sqlite";
                  // TDLog.v( "TH DB " + db_path );
                  if ( (new File(db_path)).exists() ) { // DB FILE
                    mC3Data = new DataHelper( mApp, db_path, TDVersion.DATABASE_VERSION );
                  } else {
                    TDLog.e("TH inexistent database " + db_path );
                  }
                }
                TDLock.waitSurveyLock( filename );
                int res = readSurvey( filename, path, use_survey_declination, survey_declination, color, pw );
                TDLock.releaseSurveyLock( filename );
                if ( res != SUCCESS ) {
                  TDLog.e( "TH read survey " + filename + " failed. Error code " + res );
                  TDToast.makeBad( TDInstance.formatString( R.string.error_survey_read, filename ) );
                }
              }
            } else if ( cmd.equals("equate") ) {
              // TDLog.v( "Th Equate vals " + vals.length + " path <" + path + ">" );
              idx = TDString.nextIndex( vals, idx );
              if ( idx < vals.length ) {
                String from = ThStatus.makeName( vals[idx], path );
                StringBuilder sb = new StringBuilder();
                sb.append( from );
                while ( idx < vals.length ) {
                  idx = TDString.nextIndex( vals, idx );
                  if ( idx < vals.length ) {
		    String to = ThStatus.makeName( vals[idx], path );
                    sb.append(" ").append(to);
                    shots.add( new Cave3DShot( from, to, 0.0f, 0.0f, 0.0f, 0, 0, mColor ) );
                    ++mNrEquates;
                    // TDLog.v( "Th parser, equate shot: " + from + " " + to );
                  }
                }
                mEquateTable.add( sb.toString() );
              }
            } else if ( cmd.equals("fix" ) ) { // fix allowed outside centerline block
              // TDLog.v( "TH command fix");
              Cave3DFix fix = thStatus.handleFix( vals, idx, path, cs );
              if ( fix != null ) fixes.add( fix );
            } else if ( cmd.equals("surface") ) {
              thStatus.in_surface = true;
            } else if ( cmd.equals("centerline") ) {
              thStatus.in_centerline = true;
              thStatus.in_splay = false;
            } else if ( cmd.equals("map") ) {
              thStatus.in_map = true;
            } else if ( cmd.equals("endsurvey") ) {
              --ks;
              if ( ks < 0 ) {
                TDLog.e( "Th " + filename + ":" + linenr + " negative survey level" );
              } else {
                // path = path.substring(0, survey_pos[ks]); // return to previous survey_pos in path
                path = path.substring(survey_pos[ks]); // return to previous survey_pos in path
                // TDLog.v( "Th endsurvey " );
                thStatus.in_survey = ( ks > 0 );
              }
            }
          }
        }
      }
    } catch ( IOException e ) {
      TDLog.e( "Th IO error " + e.getMessage() );
      throw new ParserException( filename, linenr );
    } catch ( NullPointerException e ) { // FIXME ANDROID-11
      TDLog.e( "Th IO null ptr " + e.getMessage() ); 
      throw new ParserException( filename, linenr );
    }
    // TDLog.v( "Th Done readFile " + filename );

    if ( shots.size() <= 0 ) {
      if ( pw != null ) pw.printf( String.format( mApp.getResources().getString( R.string.empty_survey ), surveyname ) );
      return ERR_NO_SHOTS;
    }
    // TDLog.v("Nr legs " + nr_leg + " " + leg_length + " splays " + nr_splay + " equates " + mNrEquates + " shots " + shots.size() + " " + splays.size() );
    // ogDuplicateShots(); // DEBUG
    return SUCCESS;
  } // readFile

  /** assign the surveys to the leg shots
   */
  private void setShotSurveys()
  {
    for ( Cave3DShot sh : shots ) {
      Cave3DStation sf = sh.from_station;
      Cave3DStation st = sh.to_station;
      sh.mSurvey = null;
      if ( sf != null && st != null ) {
        String sv = sh.from;
        sv = sv.substring( 1 + sv.indexOf('@', 0) );
        // TDLog.v("Th parser set shot survey: from " + sh.from + " sv " + sv );
        for ( Cave3DSurvey srv : surveys ) {
          if ( srv.hasName( sv ) ) {
            // sh.mSurvey = srv;
            // sh.mSurveyNr = srv.number;
            // srv.addShotInfo( sh );
            // srv.addShotInfo( sh );
            srv.addShot( sh );
            break;
          }
        }
        if ( sh.mSurvey == null ) {
          Cave3DSurvey survey = new Cave3DSurvey(sv, sh.mColor );
          // sh.mSurvey = survey;
          // sh.mSurveyNr = survey.number;
          // survey.addShotInfo( sh );
          surveys.add( survey );
          survey.addShot( sh );
        } 
      }
    }
  }

  /** assign the surveys to the splay shots
   */
  private void setSplaySurveys()
  {
    if ( mSplayUse == SPLAY_USE_SKIP ) return;
    for ( Cave3DShot sh : splays ) {
      String sv = null;
      Cave3DStation sf = sh.from_station;
      if ( sf == null ) {
        sf = sh.to_station;
        sv = sh.to;
      } else {
        sv = sh.from;
      }
      if ( sf != null ) {
        sv = sv.substring( 1 + sv.indexOf('@', 0) );
        for ( Cave3DSurvey srv : surveys ) {
          if ( srv.hasName( sv ) ) {
            // sh.mSurvey   = srv;
            // sh.mSurveyNr = srv.number;
            // srv.addSplayInfo( sh );
            srv.addSplay( sh );
            break;
          }
        }
      }
    }
  }

  /** process the shots
   */
  private void processShots( String survey_name )
  {
    if ( shots.size() == 0 ) return;
    // TDLog.v( "Th shots " + shots.size() + " stations " + stations.size() + " fixes " + fixes.size() );
    ArrayList< Cave3DFix > ok_fixes = new ArrayList<>(); // array of fixed stations that are in the survey

    double conv = 0; // HB_conv meridial convergence
    int bad_fixes = 0;
    for ( Cave3DFix fix : fixes ) {
      boolean found = false; 
      // when fixes are checked stations may not have been created yet, therefore the check runs on the shots
      for ( Cave3DShot s1 : shots ) { // HB
          if ( fix.hasName( s1.from ) ) { found = true; break ; }
          if ( fix.hasName( s1.to ) )   { found = true; break ; }
      }
      if ( found ) {
        ok_fixes.add( fix );
      } else {
        bad_fixes ++;
        TDLog.e("Bad fix " + fix.getFullName() + " CS " + fix.getCSName() );
      }
    }
    if ( bad_fixes > 0 ) {
      TDToast.makeWarn( R.string.error_bad_fixes );
    }

    if ( ok_fixes.size() == 0 ) {
      Cave3DShot sh = shots.get( 0 );
      ok_fixes.add( new Cave3DFix( sh.from, 0.0f, 0.0f, 0.0f, null, 1, 1, 0.0 ) ); // no WGS84 - M_TO_UNITS = 1 - zero convergence
    }
 
    int mLoopCnt = 0;
    Cave3DFix fix0 = ok_fixes.get( 0 );
    // TDLog.v( "Th Process Shots. Fix " + fix0.getFullName() + " " + fix0.x + " " + fix0.y + " " + fix0.z );

    // float loop_closure = 0.0f; // sum of loop closing shots
    mCaveLength = 0.0f;
    mSurfaceLength = 0.0f;
    mDuplicateLength = 0.0f;
    // TDLog.v( "Th shots " + shots.size() + " splays " + splays.size() + " ok_fixes " + ok_fixes.size() );

    // for ( Cave3DShot sh : shots ) {
    //   // TDLog.v( "Th shot " + sh.from + " " + sh.to );
    // }

    int used_cnt = 0; // number of used shots

    // index the stations by name, and the shots by the names of their endpoints
    HashMap< String, Cave3DStation > station_map = new HashMap<>();
    for ( Cave3DStation s : stations ) station_map.put( s.getFullName(), s );
    HashMap< String, ArrayList< Integer > > shots_at = new HashMap<>();
    for ( int k = 0; k < shots.size(); ++k ) {
      Cave3DShot sh = shots.get( k );
      addShotAt( shots_at, sh.from, k );
      if ( sh.to != null && ! sh.to.equals( sh.from ) ) addShotAt( shots_at, sh.to, k );
    }
    // shots with at least one known endpoint, to be processed in the present pass and in the next one
    // the passes keep the shots in the same order as repeated scans of the whole list
    PriorityQueue< Integer > present = new PriorityQueue<>();
    PriorityQueue< Integer > next    = new PriorityQueue<>();
    boolean[] queued = new boolean[ shots.size() ];

    for ( Cave3DFix fix : ok_fixes ) {
      // TDLog.v( "Th checking fix " + fix.getFullName() );
      if ( station_map.containsKey( fix.getFullName() ) ) { // skip fixed stations that are already included in the model
        // TDLog.v( "Th fix " + fix.getFullName() + " already used" );
        continue; // go to next fix
      }
      // TDLog.v( "Th add start station " + fix.getFullName() + " N " + fix.y + " E " + fix.x + " Z " + fix.z );
      Cave3DStation s0 = new Cave3DStation( fix.getFullName(), fix.x, fix.y, fix.z );
      // TDLog.v("Th parser add start station " + s0.getFullName() + " " + s0.getShortName() + " survey " + s0.getSurvey() );
      stations.add( s0 );
      station_map.put( s0.getFullName(), s0 );
      conv = fix.mConvergence;  // HB_conv
      // sh.from_station = s0;
      // checkStationPhoto( s0 ); PHOTO-3D TODO
      queueShots( shots_at.get( s0.getFullName() ), -1, queued, present, next );

      while ( ! present.isEmpty() ) {
        int k = present.poll();
        Cave3DShot sh = shots.get( k );
        if ( ! sh.isUsed() ) {
          Cave3DStation sf = station_map.get( sh.from );
          Cave3DStation st = station_map.get( sh.to );
          if ( sf != null ) sh.from_station = sf;
          if ( st != null ) sh.to_station = st;
          if ( sf != null && st != null ) { // LOOP
            ++ used_cnt;
            addToLengthsAndSetUsed( sh );
            // make a fake station: it is not put in the map, no shot refers to it
            Cave3DStation s = sh.getStationFromStation( sf, conv ); // HB_conv
            stations.add( s );
            s.addToName( mLoopCnt ); // s.name = s.name + "-" + mLoopCnt;
            ++ mLoopCnt;
            // loop_closure += sh.length();
            sh.to_station = s;
          } else {
            Cave3DStation s = sh.getStationFromStation( (sf != null)? sf : st, conv ); // HB_conv
            stations.add( s );
            station_map.put( s.getFullName(), s );
            if ( sf != null ) { sh.to_station = s; } else { sh.from_station = s; }
            // checkStationPhoto( s ); // PHOTO-3D TODO
            ++ used_cnt;
            addToLengthsAndSetUsed( sh );
            queueShots( shots_at.get( s.getFullName() ), k, queued, present, next );
          }
        }
        if ( present.isEmpty() ) { // start the next pass
          PriorityQueue< Integer > tmp = present;
          present = next;
          next = tmp;
        }
      }
      // TDLog.v( "Th after " + fix.getFullName() + " used shot " + used_cnt + " loops " + mLoopCnt );
    } // for ( Cave3DFix fix : ok_fixes )
    TDLog.v( "Th used shot " + used_cnt + " loops " + mLoopCnt + " total shots " + shots.size() );
    if ( survey_name != null ) {
      checkPhotoXSections( "@" + survey_name + "." );
    }

    // for ( Cave3DStation st : stations ) {
    //   TDLog.v("Th station " + st.getFullName() );
    // }
    for ( Cave3DShot sh : shots ) {
      if ( sh.isUsed() ) continue; // go to next sh
      TDLog.v( "Th unused shot " + sh.from + " " + sh.to + " " + sh.length() );
    }
    // StringBuilder sb = new StringBuilder();
    // for ( Cave3DStation st : stations ) {
    //   sb.append(" "); sb.append( st.name );
    // }
    // TDLog.v( "Th " + sb.toString() );

    if ( mSplayUse > SPLAY_USE_SKIP ) {
      // 3D splay shots
      for ( Cave3DShot sh : splays ) {
        if ( sh.isUsed() || sh.from_station != null ) continue; // go to next sh
        Cave3DStation s = station_map.get( sh.from );
        if ( s != null ) {
          sh.from_station = s;
          sh.setUsed();
          sh.to_station = sh.getStationFromStation( s, conv ); // HB_conv
        }
      }
      // FIXME XSECTIONS
      // if ( TglParser.mSplayUse == TglParser.SPLAY_USE_XSECTION ) { ... station splays ... }
    }

    computeBoundingBox();
    // TDLog.v("Th stations " + stations.size() + " center " + x0 + " " + y0 + " " + z0 );
    // TDLog.v("Th bbox E " + emin + " " + emax + " N " + nmin + " " + nmax );
  }

  /** add a shot index to the list of the shots at a station
   * @param shots_at   list of shots at a station
   * @param name       station name
   * @param k          shot index
   */
  private static void addShotAt( HashMap< String, ArrayList< Integer > > shots_at, String name, int k )
  {
    if ( name == null ) return;
    ArrayList< Integer > list = shots_at.get( name );
    if ( list == null ) {
      list = new ArrayList<>();
      shots_at.put( name, list );
    }
    list.add( k );
  }

  /** queue the shots at a newly added station
   * @param list    indices of the shots at the station
   * @param pos     index of the shot being processed
   * @param queued  whether a shot has already been queued
   * @param present shots of the present pass (after pos)
   * @param next    shots of the next pass (before pos)
   */
  private static void queueShots( ArrayList< Integer > list, int pos, boolean[] queued,
                                  PriorityQueue< Integer > present, PriorityQueue< Integer > next )
  {
    if ( list == null ) return;
    for ( int k : list ) {
      if ( queued[k] ) continue;
      queued[k] = true;
      if ( k > pos ) { present.add( k ); } else { next.add( k ); }
    }
  }

  private void addToLengthsAndSetUsed( Cave3DShot sh ) 
  {
    sh.setUsed();
    if ( sh.isSurvey() ) {
      mCaveLength += sh.length();
    } else if ( sh.isSurface() ) {
      mSurfaceLength += sh.length();
    } else if ( sh.isDuplicate() ) {
      mDuplicateLength += sh.length();
    }
  }

  /** check photos of XSections
   * @param survey_suffix   survey suffix: '@' + survey_name + '.'
   */
  private void checkPhotoXSections( String survey_suffix )
  {
    if ( mPhoto == null || mPhoto.isEmpty() ) return;

    TDLog.v("Th Parser: photos " + ( (mPhoto == null)? "null" : mPhoto.size() ) );
    for ( GlPhotoInfo photo : mPhoto ) {
      // get station with name photo.from
      Cave3DStation st_from = getStation( photo.from + survey_suffix );
      Cave3DStation st_to = getStation( photo.to + survey_suffix );
      if ( photo.interpolate( st_from, st_to ) ) {
        if ( mGlPhotoList == null ) mGlPhotoList = new ArrayList< GlPhotoInfo >();
        mGlPhotoList.add( photo );
      } else {
        TDLog.v("failed interolate photo " + photo.from + " " + photo.to );
      }
    }
    mPhoto.clear();
    TDLog.v("Th Parser: GL photos " + ( (mGlPhotoList == null)? "null" : mGlPhotoList.size() ) );
  }
 
}
