/* @file ImportParser.java
 *
 * @author marco corvi
 * @date mar 2015
 *
 * @brief TopoDroid import parser
 *
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * ----------------------------------------------------------
 */
package com.topodroid.inport;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDMath;
import com.topodroid.types.ExtendType;
import com.topodroid.TDX.SurveyInfo;
import com.topodroid.TDX.DataHelper;

// import java.io.File;
import java.io.IOException;
// import java.io.FileNotFoundException;
// import java.io.FileReader;
// import java.io.FileInputStream;
// import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.regex.Pattern;

class ImportParser
{
  protected static final int EXTEND_SPLAY = ExtendType.EXTEND_IGNORE;

  // final static String EMPTY = "";
  String mName = null;  // survey name
  String mDate = null;  // survey date
  String mTeam = TDString.EMPTY;
  String mTitle = TDString.EMPTY;
  String mDescr = TDString.EMPTY;
  float  mDeclination = SurveyInfo.DECLINATION_UNSET; // 0.0f; // one-survey declination
  protected boolean mApplyDeclination = false;
  protected boolean mValid = false;  // whether the parser is valid

  protected ArrayList< ParserShot > shots;   // centerline shots
  protected ArrayList< ParserShot > splays;  // splay shots

  protected boolean mPartial = false; // whether import was partial 
  
  boolean isPartial() { return mPartial; }

  /** @return the number of legs
   */
  public int getShotNumber()    { return shots.size(); }

  /** @return the number of splays
   */
  public int getSplayNumber()   { return splays.size(); }

  /** @return the arrays of legs
   */
  ArrayList< ParserShot > getShots() { return shots; }

  /** @return the arrays of splays
   */
  ArrayList< ParserShot > getSplays() { return splays; }

  /** check if the parser is in a valid state
   */
  protected void checkValid() 
  {
    if ( mName == null ) {
      TDLog.e("invalid: null name"); 
      mValid = false;
    } else if ( mName.length() == 0 ) {
      TDLog.e("invalid: empty name"); 
      mValid = false;
    } else if ( mDate == null ) {
      TDLog.e("invalid: null date"); 
      mValid = false;
    } else if ( shots.size() == 0 ) {
      TDLog.e("invalid: no shots" );
      mValid = false;
    } else {
      mValid = true;
    }
  }

  /** @return true if the parser is valid
   */
  public boolean isValid() { return mValid; }

  /** @return the first FROM string that is not empty, or '0' if not found 
   */
  String initStation()
  {
    for ( ParserShot sh : shots ) {
      if ( sh.from != null && sh.from.length() > 0 ) return sh.from;
    }
    return TDString.ZERO;
  }

  int mLineCnt;  // line counter

  private static Pattern pattern = Pattern.compile( "\\s+" );

  /** cstr
   * @param apply_declination  whether to apply the declination read from the file
   */
  ImportParser( boolean apply_declination ) // throws ParserException
  {
    mDate  = TDUtil.currentDate(); // TODO parsers should overwrite this
    shots  = new ArrayList<>();
    splays = new ArrayList<>();
    mApplyDeclination = apply_declination;
  }

  /** update survey metadata in the DB: data, title, declination, init_station
   * @param sid           survey ID
   * @param data_helper   database helper class
   */
  boolean updateSurveyMetadata( long sid, DataHelper data_helper ) 
  {
    boolean b1 = data_helper.updateSurveyDayAndComment( sid, mDate, mTitle );
    boolean b2 = data_helper.updateSurveyDeclination( sid, mDeclination );
    boolean b3 = data_helper.updateSurveyInitStation( sid, initStation() );
    return b1 && b2 && b3; // try all the three actions
  }
  
  /** @return the next line of the input
   * @param br    input reader
   */
  String nextLine( BufferedReader br ) throws IOException
  {
    if ( br == null ) throw new IOException( "null BufferedReader" ); // 20230118 new test
    String line = br.readLine();
    if ( line == null ) return null; // EOF
    ++mLineCnt;
    line = line.trim();
    StringBuilder ret = new StringBuilder();
    while ( line.endsWith( "\\" ) ) {
      ret.append( line, 0, line.length() - 1).append(' ');
      line = br.readLine();
      if ( line == null ) break;
      ++mLineCnt;
      line = line.trim();
    }
    if ( line != null ) ret.append( line );
    return ret.toString();
  }

  /** split a line (using a pattern)
   * @param line  line
   * @return the line tokens
   */
  String[] splitLine( String line )
  {
     return pattern.split(line); // line.split( "\\s+" );
  }
   
  /* read input file
   * @param filename name of the file to parse
   *
  void readFile( String filename ) throws ParserException
  {
    // TDLog.Log( TDLog.LOG_IO, "import parse file <" + filename + ">" );
    try {
      FileReader fr = new FileReader( filename );
      BufferedReader br = new BufferedReader( fr );
      readFile( br );
      fr.close();
    } catch ( IOException e ) {
      TDLog.e( "ERROR I/O " + e.toString() );
      throw new ParserException();
    }
    TDLog.Log( TDLog.LOG_THERION, "ImportParser shots "+ shots.size() +" splays "+ splays.size()  );
  }

  void readFile( FileReader fr ) throws ParserException
  {
    try {
      BufferedReader br = new BufferedReader( fr );
      readFile( br );
      fr.close();
    } catch ( IOException e ) {
      TDLog.e( "ERROR I/O " + e.toString() );
      throw new ParserException();
    }
  }

  void readFile( BufferedReader br ) throws ParserException
  {
  }
   */

  // /** @return the input reader - MOVED to TDio
  //  * @param isr  input stream
  //  * @param filename file full pathname (used if the stream is null)
  //  */
  // static BufferedReader getBufferedReader( InputStreamReader isr, String filename )
  // {
  //   try {
  //     if ( isr == null ) {
  //       isr = new InputStreamReader( new FileInputStream( filename ) );
  //     }
  //     return new BufferedReader( isr );
  //   } catch ( FileNotFoundException e ) {
  //     TDLog.e("File not found");
  //   }
  //   return null;
  // }

  // /** extract the survey name from the filename - MOVED to TDio
  //  * @param filename  file name
  //  * @return survey name 
  //  */
  // static protected String extractName( String filename )
  // {
  //   int pos = filename.lastIndexOf( '/' );
  //   if ( pos < 0 ) { pos = 0; } else { ++pos; }
  //   int ext = filename.lastIndexOf( '.' ); if ( ext < 0 ) ext = filename.length();
  //   return filename.substring( pos, ext );
  // }

  protected float checkApplyDeclination( float ber, float decl ) 
  {
    if ( mApplyDeclination && decl < SurveyInfo.DECLINATION_MAX ) {
      return TDMath.in360( ber + decl );
    }
    return TDMath.in360( ber );
  }

  /** @return true if the input is a finite number
   * @param x  input float
   */
  protected static boolean isNumber( float x ) 
  {
    return ! ( Float.isInfinite(x) || Float.isNaN(x) );
  }

  /** @return true if the input is a finite number
   * @param s  input string
   */
  protected static boolean isFloat( String s )
  {
    try {
      float f = Float.parseFloat( s );
      return ! ( Float.isNaN( f ) || Float.isInfinite( f ) );
    } catch ( NumberFormatException e ) {
      return false;
    }
  }
}
