/** @file TDio.java
 *
 * @author marco corvi
 * @date may 2020
 *
 * @brief TopoDroid I/O utility
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;

import java.util.Locale;

public class TDio
{

  /** @return a buffered reader on the given input stream or filepath
   * @param isr      input stream reader (null = not specified)
   * @param filename filepath - used if the input stream is not specified
   *
   */
  public static BufferedReader getBufferedReader( InputStreamReader isr, String filename )
  {
    try {
      if ( isr == null ) {
        isr = new InputStreamReader( new FileInputStream( filename ) );
      }
      return new BufferedReader( isr );
    } catch ( FileNotFoundException e ) {
      TDLog.e("File not found");
    }
    return null;
  }

  /** extract the name from a filepath - last token between '/' and '.'
   * @param filename   filepath
   * @return name
   */
  public static String extractName( String filename )
  {
    int pos = filename.lastIndexOf( '/' );
    if ( pos < 0 ) { pos = 0; } else { ++pos; }
    int ext = filename.lastIndexOf( '.' ); if ( ext < 0 ) ext = filename.length();
    return filename.substring( pos, ext );
  }

  /** @return <name,extension> from a filename (empty pair if filename is null)
   * @param filename filename
   */
  public static StringPair getNameAndExtension( String filename )
  {
    StringPair ret = new StringPair();
    if ( filename == null ) return ret;
    int ros = filename.indexOf(":"); // drop the "content" header
    if ( ros >= 0 ) filename = filename.substring( ros+1 ); 
    int slash = filename.lastIndexOf("/");
    if ( slash >= 0 ) filename = filename.substring( slash + 1 );
    int pos   = filename.lastIndexOf("."); 
    ret.setSecond( (pos >= 0 )? filename.substring( pos ).toLowerCase( Locale.getDefault() ) : "" ); // extension with leading '.'
    ret.setFirst( TDString.spacesToUnderscore( (pos > 0 )? filename.substring( 0, pos ) : filename ) ); // [muddymohawk end]
    return ret;
  }

}
 
