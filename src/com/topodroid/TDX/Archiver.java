/* @file Archiver.java
 *
 * @author marco corvi
 * @date june 2012
 *
 * @brief TopoDroid survey archiver
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDString;
import com.topodroid.util.TDFile;
import com.topodroid.util.TDsafUri;
import com.topodroid.util.TDVersion;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.TDStatus;
// import com.topodroid.types.PlotType;

import android.os.ParcelFileDescriptor;
import android.net.Uri;

import java.io.File;
import java.io.IOException;
import java.io.FileNotFoundException;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.StringReader;

import java.io.InputStream;
import java.io.FileInputStream;
import java.io.BufferedInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.FileOutputStream;
import java.io.BufferedOutputStream;
import java.util.Enumeration;
// import java.util.zip.DataFormatException;
import java.util.zip.ZipOutputStream;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;
// import java.util.zip.Inflater;
import java.util.zip.ZipFile;

// import java.nio.charsets.StandardCharsets; // API-19

import java.util.List;
import java.util.Locale;
// import java.util.ArrayList;

// import android.content.Context;
// import android.content.Intent;

public class Archiver
{
  private static final int BUF_SIZE = 4096;
  private byte[] data; // = new byte[ BUF_SIZE ];

  private String mZipname;
  // private static String mManifestPath = null;

  private final static int ERR_OK_WITH_COLOR_RESET = 1;
  private final static int ERR_OK         =   0;
  private final static int ERR_IO         =  -1;
  private final static int ERR_TD_OLD     =  -2;
  private final static int ERR_DB_OLD     =  -3;
  private final static int ERR_DB_NEW     =  -4;
  private final static int ERR_NAME       =  -5;
  private final static int ERR_SURVEY     =  -6;
  private final static int ERR_NO_DB      =  -7;      
  private final static int ERR_SQL        =  -8;
  private final static int ERR_NUMBER     =  -9;
  private final static int ERR_FORMAT     = -10;
  private final static int ERR_FILE       = -11;
  private final static int ERR_MF_IO      = -12;
  private final static int ERR_MF_MISS    = -13;
  private final static int ERR_SIZE       = -14;
  private final static int ERR_CAST       = -15;
  private final static int ERR_UNKNOWN    = -16;


  private final static String[] mManifestError = {
     "ok",
     "IO error",
     "archive version mismatch",
     "database version mismatch: manifest_DB_version < min_DB_version",
     "database version mismatch: manifest_DB_version > current DB_version",
     "survey name does not match filename",
     "survey already present",
     "no database", // 7
     "SQL error",
     "number format error",
     "mamifest format", // 10
     "manifest not found",
     "manifest IO error",
     "missing manifest",
     "file size error",
     "class cast error",
     "unexpected error"
  };

  // --------------------------------------------------------------------

  /** @return the manifest error string
   * @param k manifest error code (neg. = error)
   */
  static String getManifestError( int k )
  {
    if ( k >= 0 ) return mManifestError[0];
    if ( k <= ERR_UNKNOWN ) return mManifestError[ERR_UNKNOWN];
    return mManifestError[-k];
  }


  /** cstr
   */
  public Archiver( ) // TopoDroidApp app
  {
    data = new byte[ BUF_SIZE ];
  }

  /** add an entry to the ZIP archive
   * @param zos       zip output stream
   * @param name      zip-entry file
   * @param filepath  zip-entry pathname
   * @return true if successful
   */
  private boolean addEntry( ZipOutputStream zos, File name, String filepath )
  {
    if ( name == null || ! name.exists() ) return false;
    boolean ret = false;
    BufferedInputStream bis = null;
    try { 
      // TDLog.v( "ZIP add file " + name.getPath() );
      bis = new BufferedInputStream( TDFile.getFileInputStream( filepath ), BUF_SIZE );
      ZipEntry entry = new ZipEntry( name.getName() );
      int cnt;
      zos.putNextEntry( entry );
      while ( (cnt = bis.read( data, 0, BUF_SIZE )) != -1 ) {
        zos.write( data, 0, cnt );
      }
      zos.closeEntry( );
      ret = true;
    } catch (FileNotFoundException e ) {
      TDLog.e( "ZIP 1 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      TDLog.e( "ZIP 1 IO error " + e.getMessage() );
    } finally {
      if ( bis != null ) try { bis.close(); } catch (IOException e ) { /* ret = false; */ }
    }
    // TDLog.v( "ZIP add file " + name.getPath() + " return " + ret );
    return ret;
  }

  /** add an entry to the ZIP archive
   * @param zos       zip output stream
   * @param subdir    entry-file subdirectory 
   * @param filename  zip-entry filename
   * @return true if successful
   */
  private boolean addEntry( ZipOutputStream zos, String subdir, String filename )
  {
    // TDLog.v( "ZIP add entry. subdir: " + subdir + " filename: " + filename );
    boolean ret = false;
    BufferedInputStream bis = null;
    try { 
      // TDLog.Log( TDLog.LOG_IO, "ZIP add file " + file.getPath() );
      bis = new BufferedInputStream( TDFile.getMSinput( subdir, filename, "application/octet-stream" ), BUF_SIZE );
      ZipEntry entry = new ZipEntry( filename );
      int cnt;
      zos.putNextEntry( entry );
      while ( (cnt = bis.read( data, 0, BUF_SIZE )) != -1 ) {
        zos.write( data, 0, cnt );
      }
      zos.closeEntry( );
      ret = true;
    } catch (FileNotFoundException e ) {
      TDLog.e( "ZIP 2 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      TDLog.e( "ZIP 2 IO error " + e.getMessage() );
    } finally {
      if ( bis != null ) try { bis.close(); } catch (IOException e ) { /* ret = false; */ }
    }
    return ret;
  }

  /** add an optional entry to the ZIP archive
   * @param zos       zip output stream
   * @param name      entry name
   * @param filepath  zip-entry pathname
   * @return false if the file exists but entry could not be added to the archive (a. pologea)
   */
  private boolean addOptionalEntry( ZipOutputStream zos, File name, String filepath )
  {
    if ( name == null || ! name.exists() ) return true;
    // TDLog.v( "ZIP optional file " + name.getPath() );
    boolean ret = false;
    BufferedInputStream bis = null;
    try { 
      // TDLog.Log( TDLog.LOG_IO, "ZIP add file " + name.getPath() );
      bis = new BufferedInputStream( TDFile.getFileInputStream( filepath ), BUF_SIZE );
      ZipEntry entry = new ZipEntry( name.getName() );
      int cnt;
      zos.putNextEntry( entry );
      while ( (cnt = bis.read( data, 0, BUF_SIZE )) != -1 ) {
        zos.write( data, 0, cnt );
      }
      zos.closeEntry( );
      ret = true;
    } catch (FileNotFoundException e ) {
      TDLog.e( "ZIP 3 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      TDLog.e( "ZIP 3 IO error " + e.getMessage() );
    } finally {
      if ( bis != null ) try { bis.close(); } catch (IOException e ) { TDLog.v("ZIP IO " + e.getMessage() ); }
    }
    return ret;
  }

  /** add a directory to the ZIP archive
   * @param zos       zip output stream
   * @param dir       directory
   * @param dirname   directory name
   * @return false if the file exists but entry could not be added to the archive (a. pologea)
   */
  private boolean addDirectory( ZipOutputStream zos, File dir, String dirname )
  {
    if ( ! dir.exists() ) return true;
    // TDLog.v( "ZIP add dir " + dir.getPath() );
    boolean ret = true;
    File[] files = dir.listFiles();
    if ( files != null ) {
      for ( File file : files ) { // listFiles MAY NullPointerException
        // TDLog.v("ZIP dir file " + file.getPath() );
        if (file.isFile()) ret &= addOptionalEntry(zos, file, file.getPath() ); 
      }
    }
    return ret;
  }

  // /** used to compress shapefiles
  //  * @param zipdir    zip folder
  //  * @param zipname   zip-filename
  //  * @param subdir    files subdirectory
  //  * @param filenames file names
  //  * @return true if successful
  //  */
  // public boolean compressFiles( String zipdir, String zipname, String subdir, List< String > filenames )
  // {
  //   // here zipname is the full absolute zipfile path
  //   // TDLog.v( "ZIP-compress files to " + zipdir + " " + zipname );
  //   ZipOutputStream zos = null;
  //   boolean ret = true;
  //   try {
  //     zos = new ZipOutputStream( new BufferedOutputStream( TDFile.getMSoutput( zipdir, zipname, "application/octet-stream" ) ) );
  //     for ( String filename : filenames ) {
  //       // the file.getPath() is the full absolute file path
  //       // TDLog.v( "ZIP-compress add file " + file.getPath() );
  //       ret &= addEntry( zos, subdir, filename );
  //     }
  //     // for ( File file : files ) TDFile.deleteFile( file );
  //   } catch ( FileNotFoundException e ) {
  //     TDLog.e( "ZIP 4 file not found " + e.getMessage() );
  //   } catch ( IOException e ) {
  //     TDLog.e( "ZIP 4 IO error " + e.getMessage() );
  //     // FIXME
  //   } finally {
  //     if ( zos != null ) try { zos.close(); } catch ( IOException e ) { 
  //       ret = false;
  //       // TDLog.e("ZIP compress close error");
  //     }
  //   }
  //   return ret;
  // }

  /** compress a set of files from a subdirectory
   * @param os        output stream
   * @param subdir    subdirectory
   * @param filenames files to compress
   * @return true if successful
   */
  public boolean compressFiles( OutputStream os, String subdir, List< String > filenames )
  {
    // here zipname is the full absolute zipfile path
    // TDLog.v( "ZIP-compress files. subdir " + subdir );
    ZipOutputStream zos; //  = null;
    boolean ret = true;
    // try {
      zos = new ZipOutputStream( new BufferedOutputStream( os ) );
      for ( String filename : filenames ) {
        // the file.getPath() is the full absolute file path
        // TDLog.v( "ZIP-compress files: add file " + filename );
        ret &= addEntry( zos, subdir, filename );
      }
      // for ( File file : files ) TDFile.deleteFile( file );
    // } catch ( FileNotFoundException e ) {
    //   TDLog.e( "ZIP 5 file not found " + e.getMessage() );
    // } catch ( IOException e ) {
    //   TDLog.e( "ZIP 5 IO error " + e.getMessage() );
    //   FIXME
    // } finally {
      // if ( zos != null ) // always true
      try { zos.close(); } catch ( IOException e ) {
        ret = false;
        // TDLog.e("ZIP compress close error");
      }
    // }
    return ret;
  }

  /** compress symbol files
   * @param zipfile  compressed zip file
   * @param lib      symbol library
   * @param type     symbols type
   * @return true if successful
   */
  private boolean compressSymbols( File zipfile, SymbolLibrary lib, String type )
  {
    if ( lib == null ) return false;
    if ( ! (TDFile.getPrivateDir( type )).exists() ) return false;
    // TDLog.v( "ZIP symbols zip " + zipfile.getPath() );
    List< Symbol > symbols = lib.getSymbols();
    ZipOutputStream zos = null;
    boolean ret = true; // whether all the entries have been processed
    try { 
      zos = new ZipOutputStream( new BufferedOutputStream( new FileOutputStream( zipfile ) ) );
      for ( Symbol symbol : symbols ) {
        if ( symbol.isEnabled() ) {
          String filename = symbol.getThName(); // 2023-01-31 this is already deprifixed_u
          // THERION-U: filename = Symbol.deprefix_u( filename );
          // String filepath = type + "/" + filename; // fix (a. pologea)
          File symbolfile = TDFile.getPrivateFile( type, filename );
          String filepath = symbolfile.getPath(); // full pathname: the entry is read from it
          // TDLog.v( "ZIP symbols compress " + type + " " + filepath );
          // ret &= addOptionalEntry( zos, TDFile.getPrivateFile( type, filename ), filepath ); // fix (a. pologea)
          ret &= addOptionalEntry( zos, symbolfile, filepath );
        }
      }
    } catch ( FileNotFoundException e ) {
      return false;
    } finally {
      if ( zos != null ) try { zos.close(); } catch ( IOException e ) { TDLog.e("ZIP-symbol close error"); }
    }
    return ret;
  }

  /** uncompress symbol files
   * @param zin      compressed input stream
   * @param type     symbols type
   * @param prefix   symbol prefix in the database config table
   * @return true is a symbol has been uncompressed
   */
  static private boolean uncompressSymbols( InputStream zin, String type, String prefix )
  {
    if ( ! (TDLevel.overExpert && TDSetting.mZipWithSymbols ) ) return false;
    boolean ret = false;
    // TDLog.v( "ZIP-uncompress symbol type " + type + " prefix " + prefix );
    File tempfile = TDFile.getExternalFile( null, "tmp.zip" );
    FileOutputStream fout; // = null;
    int c;
    byte[] sbuffer = new byte[4096];
    try { 
      fout = new FileOutputStream( tempfile );
      while ( ( c = zin.read( sbuffer ) ) != -1 ) fout.write(sbuffer, 0, c);
      fout.close();
      // fout = null;
      // uncompress symbols zip
      ZipEntry sze;
      FileInputStream fis = new FileInputStream( tempfile );
      ZipInputStream szin = new ZipInputStream( fis );
      while ( ( sze = szin.getNextEntry() ) != null ) { // NOTE getNextEntry() throws ZipException if zip file entry name contains '..' or starts with '/'
        File symbolfile = TDFile.getPrivateFile( type, sze.getName() );
        // TDLog.v( "ZIP try to uncompress symbol " + type + " " + sze.getName() );
        if ( ! symbolfile.exists() ) { // don't overwrite
          // TDLog.v( "ZIP-uncompress symbol " + symbolfile.getPath() );
          // FileOutputStream sfout = TDFile.getFileOutputStream( symbolfilename ); // uncompress symbols zip
          FileOutputStream sfout = new FileOutputStream( symbolfile ); 
          while ( ( c = szin.read( sbuffer ) ) != -1 ) sfout.write(sbuffer, 0, c);
          sfout.close();
          ret = true;
          // add symbol to library and enable it
        }
        szin.closeEntry();
        // need to get the thname from the file
        // FileInputStream sfis = TDFile.getFileInputStream( symbolfilename );
        FileInputStream sfis = new FileInputStream( symbolfile );
        BufferedReader br = new BufferedReader( new InputStreamReader( sfis, "UTF-8" /* StandardCharsets.UTF_8 */ ) ); // String iso = "UTF-8";
        String line;
        while ( (line = br.readLine()) != null ) {
          line = line.trim();
          if ( line.startsWith("th_name") ) {
            String th_name = line.substring(8).trim();
            // TDLog.v( "ZIP enable " + th_name );
            TopoDroidApp.mData.setSymbolEnabled( prefix + th_name, true );
            break;
          }
        }
        sfis.close();
      }
      fis.close();
    } catch ( FileNotFoundException e1 ) { 
      TDLog.e( "ZIP 9 file not found " + e1.getMessage() );
    } catch ( IOException e2 ) {
      TDLog.e( "ZIP 9 IO error " + e2.getMessage() );
    } finally {
      TDFile.deleteFile( tempfile );
    }
    return ret;
  }

  /** archive the current survey - compress to the default zip file
   * @param app   application
   * @param uri   output URI (if null the default output zipfile is used)
   * @return true if everything successfully included in the zip
   */
  boolean archiveSurvey( TopoDroidApp app, Uri uri )
  {
    if ( TDInstance.sid < 0 ) return false;
    DataHelper app_data = TopoDroidApp.mData;
    // if ( app_data == null ) return false;
    
    // File temp = null;
    String survey = TDInstance.survey;
    boolean ret = true;

    // TDLog.v( "ZIP export survey " + survey );

    ParcelFileDescriptor pfd = null;
    ZipOutputStream zos = null;
    try {
      String pathname;
      if ( uri == null ) {
        if ( TDSetting.mZipOverwrite ) {
          mZipname = TDPath.getSurveyZipFile( survey );
        } else {
          int k = 0;
          do {
            ++ k;
            mZipname = TDPath.getSurveyZipFile( String.format(Locale.US, "%s.%d", survey, k) );
          } while ( TDPath.existPath( mZipname ) );
        }
        TDPath.checkPath( mZipname );
        zos = new ZipOutputStream( new BufferedOutputStream( TDFile.getFileOutputStream( mZipname ) ) );
      } else {
        pfd = TDsafUri.docWriteFileDescriptor( uri );
        zos = new ZipOutputStream( new BufferedOutputStream( TDsafUri.docFileOutputStream( pfd ) ) );
      }

      pathname = TDPath.getManifestFile( ); // The first entry must be the manifest 
      app.writeManifestFile();
      // TDLog.v("ZIP manifest file " + pathname );
      ret &= addEntry( zos, TDFile.getTopoDroidFile(pathname), pathname );
      // TDLog.v("ZIP archive post-manifest returns " + ret );

      pathname = TDPath.getSqlFile( );
      app_data.dumpToFile( pathname, TDInstance.sid );
      // TDLog.v("ZIP sqlite file " + pathname );
      ret &= addEntry( zos, TDFile.getTopoDroidFile(pathname), pathname );
      // TDLog.v("ZIP archive post-sqlite returns " + ret );

      pathname = TDPath.getSurveyNoteFile( survey );
      // TDLog.v("ZIP note file " + pathname );
      ret &= addOptionalEntry( zos, TDFile.getTopoDroidFile( pathname ), pathname );

      if ( TDLevel.overExpert && TDSetting.mZipWithSymbols ) {
        File file = TDFile.getExternalFile( null, "points.zip" );
        if ( compressSymbols( file, BrushManager.getPointLib(), TDPath.getSymbolPointDirname() ) )  {
          ret &= addOptionalEntry( zos, file, file.getPath() /* "points.zip" */ );
        }
        file = TDFile.getExternalFile( null, "lines.zip" );
        if ( compressSymbols( file, BrushManager.getLineLib(), TDPath.getSymbolLineDirname() ) )  {
          ret &= addOptionalEntry( zos, file, file.getPath() /* "lines.zip" */ );
        }
        file = TDFile.getExternalFile( null, "areas.zip" );
        if ( compressSymbols( file, BrushManager.getAreaLib(), TDPath.getSymbolAreaDirname() ) )  {
          ret &= addOptionalEntry( zos, file, file.getPath() /* "areas.zip" */ );
        }
      }

/* FIXME_SKETCH_3D *
      List< Sketch3dInfo > sketches  = app_data.selectAllSketches( TDInstance.sid, TDStatus.NORMAL );
      for ( Sketch3dInfo skt : sketches ) {
        ret &= addEntry( zos, TDFile.getTopoDroidFile( TDPath.getSurveySketchOutFile( survey, skt.name ) ) );
      }
      sketches  = app_data.selectAllSketches( TDInstance.sid, TDStatus.DELETED );
      for ( Sketch3dInfo skt : sketches ) {
        ret &= addEntry( zos, TDFile.getTopoDroidFile( TDPath.getSurveySketchOutFile( survey, skt.name ) ) );
      }
/* END_SKETCH_3D */

      List< PlotInfo > plots  = app_data.selectAllPlots( TDInstance.sid, TDStatus.NORMAL );
      for ( PlotInfo plt : plots ) {
        pathname = TDPath.getSurveyPlotTdrFile( survey, plt.name ); // N.B. plot file CAN be missing
        // TDLog.v("ZIP plot-file " + pathname );
        ret &= addOptionalEntry( zos, TDFile.getTopoDroidFile( pathname ), pathname );
      }

      plots  = app_data.selectAllPlots( TDInstance.sid, TDStatus.DELETED );
      for ( PlotInfo plt : plots ) {
        pathname = TDPath.getSurveyPlotTdrFile( survey, plt.name );
        ret &= addOptionalEntry( zos, TDFile.getTopoDroidFile( pathname ), pathname );
      }

      pathname = TDPath.getSurveyPhotoDir( survey );
      // TDLog.v("ZIP photo dir " + pathname );
      ret &= addDirectory( zos, TDFile.getTopoDroidFile( pathname ), pathname );

      pathname = TDPath.getSurveyAudioDir( survey );
      // TDLog.v("ZIP audio dir " + pathname );
      ret &= addDirectory( zos, TDFile.getTopoDroidFile( pathname ), pathname );

      // ret = true;
    } catch ( FileNotFoundException e ) {
      TDLog.e("ZIP 6 file not found " + e.getMessage() );
      ret = false;
    } catch ( IOException e ) {
      TDLog.e("ZIP 6 IO error " + e.getMessage() );
      // FIXME
    } finally {
      if ( zos != null ) try { zos.close(); } catch ( IOException e ) { TDLog.e("ZIP 6 close error"); }
      if ( pfd != null ) TDsafUri.closeFileDescriptor( pfd );
      TDFile.deleteFile( TDPath.getSqlFile() );
    }
    // TDLog.v("ZIP archive returns " + ret );
    return ret;
  }

  /** decompress a zip entry
   * @param zin    zip input stream
   * @param ze     zip entry
   * @param fout   entry output stream
   * @note the zip input stream must be aligned to the entry
   * @return ...
   */
  private static int decompressEntry( InputStream zin, ZipEntry ze, FileOutputStream fout )
  {
    // int csize = (int)ze.getCompressedSize(); // cannot rely on sizes attributes
    // int dsize = (int)ze.getSize();
    // TDLog.v( "decompress entry: " + ze.getName() );
    byte[] data = new byte[ 4096 ];
    int size = 0;
    try {
      int c;
      while ( ( c = zin.read( data ) ) != -1 ) {
        fout.write(data, 0, c);
        size += c;
      }
      // Inflater decompresser = new Inflater();
      // decompresser.setInput( data, 0, csize );
      // buffer = new byte[ dsize ];
      // size = decompresser.inflate( buffer );
      // decompresser.end();
    } catch ( IOException e ) {
      TDLog.e("ZIP decompress entry: " + e.getMessage() );
      return ERR_IO;
    }
    // TDLog.v( "decompress entry: size " + size );
    return size;
  }

  private static int decompressEntry( InputStream zin, ZipEntry ze, ByteArrayOutputStream bout )
  {
    byte[] data = new byte[ 4096 ];
    int size = 0;
    try {
      int c;
      while ( ( c = zin.read( data ) ) != -1 ) {
        bout.write(data, 0, c);
        size += c;
      }
    } catch ( IOException e ) {
      TDLog.e("ZIP decompress entry to byte array: " + e.getMessage() );
      return ERR_IO;
    }
    return size;
  }

  /** check a  manifest file
   * @param manifest   content of manifest 
   * @return
   *  >=0 ok
   * -1 IO error
   * -2 archive version mismatch
   * -3 database version mismatch: manifest_DB_version < min_DB_version
   * -4 database version mismatch: manifest_DB_version > current DB_version
   * -5 survey name does not match filename
   * -6 survey already present
   * -7 no database
   * -8 number format error
   * -10 manifest format error
   * -11 manifest file not found
   * -12 ...
   * -13 unknown error
   */
  static private void checkManifestFile( TopoDroidApp app, String manifest, ManifestInfo info )
  {
    String line;
    int version_code = 0;
    int ret = ERR_UNKNOWN;
    try {
      // FileReader fr = TDFile.getFileReader( filename );
      StringReader fr = new StringReader( manifest );
      BufferedReader br = new BufferedReader( fr );
      // first line is version
      line = br.readLine().trim();
      ret = checkVersionLine( line );
      if ( ret < 0 ) {
        info.setError( ret );
        TDLog.e( "MANIFEST failed version line check" );
        return;
      }

      line = br.readLine().trim();
      try {
        info.dbVersion = Integer.parseInt( line );
      } catch ( NumberFormatException e ) {
        TDLog.e( "MANIFEST DB version format error: " + line );
        info.setError( ERR_NUMBER );
        return;
      }
      
      if ( ! ( info.dbVersion >= TDVersion.DATABASE_VERSION_MIN ) ) {
        TDLog.e( "MANIFEST DB version mismatch: found " + info.dbVersion + " min " + TDVersion.DATABASE_VERSION_MIN );
        info.setError( ERR_DB_OLD );
        return;
      }
      if ( ! ( info.dbVersion <= TDVersion.DATABASE_VERSION ) ) {
        TDLog.e( "MANIFEST DB version mismatch: found " + info.dbVersion + " current " + TDVersion.DATABASE_VERSION );
        info.setError( ERR_DB_NEW );
        return;
      }

      info.surveyName = TDString.spacesToUnderscore( br.readLine().trim() );
      // TDLog.v("MANIFEST read <" + info.surveyName + ">" );
      if ( TopoDroidApp.mData == null ) {
        TDLog.e( "MANIFEST app has no database");
        info.setError( ERR_NO_DB );
        return;
      }
      if ( TDString.isNullOrEmpty( info.surveyName ) || TopoDroidApp.mData.hasSurveyName( info.surveyName ) ) {
        TDLog.e( "MANIFEST survey exists or empty: <" + info.surveyName + ">" );
        info.setError( ERR_SURVEY );
        return;
      }
      info.setError( ret ); // manifest OK: 0, or 1 if the archive is newer than this app
      // fr.close();
    } catch ( NumberFormatException e ) {
      TDLog.e( "MANIFEST error: " + e.getMessage() );
      info.setError( ERR_NUMBER );
    } catch ( FileNotFoundException e ) {
      TDLog.e( "MANIFEST file not found: " + e.getMessage() );
      info.setError( ERR_FILE );
    } catch ( IOException e ) {
      TDLog.e( "MANIFEST I/O error: " + e.getMessage() );
      info.setError( ERR_MF_IO );
    }
  }

  /** check the version line of a manifest file - called by checkManifestFile
   * @param version_line version line
   * @return
   *   -10 manifest format error
   *   -2  version is too old
   *   0   version is in acceptable range
   *   1   version is newer than this app
   */
  static private int checkVersionLine( String version_line )
  {
    int ret = 0;
    int version_code = 0;
    String[] vers = version_line.split(" ");
    for ( int k=1; k<vers.length; ++ k ) {
      if ( vers[k].length() > 0 ) {
        try {
          version_code = Integer.parseInt( vers[k] );
          break;
        } catch ( NumberFormatException e ) { 
          // this is OK
        }
      }
    }
    if ( version_code == 0 ) {
      String[] ver = vers[0].split("\\.");
      int major = 0;
      int minor = 0;
      int sub   = 0;
      char vch  = ' '; // char order: ' ' < A < B < ... < a < b < ... < '}' 
      if ( ver.length > 2 ) { // M.m.sv version code
        try {
          major = Integer.parseInt( ver[0] );
          minor = Integer.parseInt( ver[1] );
        } catch ( NumberFormatException e ) {
          TDLog.e( "parse error: major/minor " + ver[0] + " " + ver[1] );
          return ERR_FORMAT;
        }
        int k = 0;
        while ( k < ver[2].length() ) {
          char ch = ver[2].charAt(k);
          if ( ch < '0' || ch > '9' ) { vch = ch; break; }
          sub = 10 * sub + (int)(ch - '0');
          ++k;
        }
        // TDLog.v( "ZIP version " + major + " " + minor + " " + sub );
        if (    ( major <  TDVersion.MAJOR_MIN )
             || ( major == TDVersion.MAJOR_MIN && minor < TDVersion.MINOR_MIN )
             || ( major == TDVersion.MAJOR_MIN && minor == TDVersion.MINOR_MIN && sub < TDVersion.SUB_MIN ) 
          ) {
          TDLog.e( "archive version mismatch: " + version_line + " < " + TDVersion.MAJOR_MIN + "." + TDVersion.MINOR_MIN + "." + TDVersion.SUB_MIN );
          return ERR_TD_OLD;
        }
        if (    ( major > TDVersion.MAJOR ) 
             || ( major == TDVersion.MAJOR && minor > TDVersion.MINOR )
             || ( major == TDVersion.MAJOR && minor == TDVersion.MINOR && sub > TDVersion.SUB ) ) {
          ret = 1; 
        } else if ( major == TDVersion.MAJOR && minor == TDVersion.MINOR && sub == TDVersion.SUB && vch > ' ' ) {
          if ( TDVersion.VCH == ' ' ) { 
            ret = 1;
          } else if ( TDVersion.VCH <= 'Z' && ( vch >= 'a' || vch < TDVersion.VCH ) ) { // a-z or vch(A-Z) < VCH
            ret = 1;
          } else if ( TDVersion.VCH >= 'a' && vch < TDVersion.VCH ) { // A-Z < a-z 
            ret = 1;
          }
        }

      } else { // version code
        try {
          version_code = Integer.parseInt( ver[0] );
          if ( version_code < TDVersion.CODE_MIN ) {
            TDLog.e( "archive version mismatch: " + version_line + " < " + TDVersion.CODE_MIN );
            return ERR_TD_OLD;
          }
        } catch ( NumberFormatException e ) {
          TDLog.e( "parse error: version code " + ver[0] + " " + e.getMessage() );
          return ERR_NUMBER;
        }
        if ( version_code > TDVersion.VERSION_CODE ) ret = 1;
      }
    } else {
      if ( version_code > TDVersion.VERSION_CODE ) ret = 1;
    }
    // TDLog.v("ZIP check version return " + ret );
    return ret;
  }

  @SuppressWarnings("unchecked") // ClassCastExeption is caught
  public int unArchive( TopoDroidApp app, String filename, boolean force )
  {
    // TDLog.v("ZIP 7 un-archive file " + filename );
    boolean sql_success = false;
    String pathname;
    // mManifestPath = null;
    DataHelper app_data = TopoDroidApp.mData;
    ManifestInfo info = new ManifestInfo( ERR_UNKNOWN );
    try {
      // byte buffer[] = new byte[36768];
      // byte[] buffer = new byte[4096];
      ZipEntry ze;
      // TDLog.Log( TDLog.LOG_ZIP, "unzip " + filename );
      ZipFile zip = new ZipFile( filename );
      ze = zip.getEntry( "manifest" );
      if ( ze == null ) {
        info.setError( ERR_MF_MISS ); 
        return ERR_FILE;
      }
      // pathname = TDPath.getManifestFile( );
      // TDPath.checkPath( pathname );
      // FileOutputStream fout = TDFile.getFileOutputStream( pathname );
      ByteArrayOutputStream bout = new ByteArrayOutputStream();
      InputStream zin = zip.getInputStream( ze );
      int msize = decompressEntry( zin, ze, bout );
      // fout.close();
      if ( msize > 0 ) {
        // int c; while ( ( c = is.read( mbuffer ) ) != -1 ) fout.write(mbuffer, 0, c);
        checkManifestFile( app, bout.toString(), info );
        // TDLog.v( "ZIP 7 manifest: " + ze.getName() + " size " + msize + " ok " + info.error + " survey " + info.surveyName );
      }
      // TDFile.deleteFile( pathname );
      // TDLog.Log( TDLog.LOG_ZIP, "un-archived manifest " + info.error );
      if ( info.error < 0 ) {
        TDLog.e("ZIP 7 bad manifest " + info.error );
        if ( ! force ) {
          zip.close();
          return info.error;
        } else {
          info.setError( ERR_OK ); // reset with no error
        }
      }
      // byte buffer[] = new byte[36768];
      // byte[] buffer = new byte[4096];
      // int nr_entry = 0;
      Enumeration<ZipEntry> entries = (Enumeration<ZipEntry>)zip.entries(); // FIXME "unchecked cast"
      while ( entries.hasMoreElements() ) {
        ze = entries.nextElement();
        // TDLog.v("ZIP 7 entry " + ze.getName() );
        // ++ nr_entry;
        if ( ze.isDirectory() ) {
          TDFile.makeTopoDroidDir( TDPath.getDirFile( ze.getName() ) );
        } else if ( ze.getName().equals( "manifest" ) ) {
          // skip
        } else {
          zin = zip.getInputStream( ze );
          // TDLog.Log( TDLog.LOG_ZIP, "Zip entry " + nr_entry + " \"" + ze.getName() + "\"" );
          boolean sql = false;
          pathname = null;
          if ( ze.getName().equals( "survey.sql" ) ) {
            pathname = TDPath.getSqlFile();
            sql = true;
          // /* FIXME_SKETCH_3D *
          // } else if ( ze.getName().endsWith( TDPath.TH3 ) ) {
          //   pathname = TDPath.getTh3File( ze.getName() );
          // * END_SKETCH_3D */
          } else if ( ze.getName().endsWith( TDPath.TDR ) ) { // PLOTS
            pathname = TDPath.getTdrFile( ze.getName() );
          } else if ( ze.getName().endsWith( TDPath.TXT ) ) { // NOTES
            pathname = TDPath.getNoteFile( ze.getName() );
          } else if ( ze.getName().endsWith( ".wav" ) ) { // AUDIOS
            pathname = TDPath.getSurveyAudioDir( info.surveyName );
            TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getSurveyAudioFile( info.surveyName, ze.getName() );
          } else if ( ze.getName().endsWith( ".jpg" ) ) { // PHOTOS JPG
            pathname = TDPath.getSurveyPhotoDir( info.surveyName ); // FIXME need survey dir
            TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getSurveyJpgFile( info.surveyName, ze.getName() );
          } else if ( ze.getName().endsWith( ".png" ) ) { // PHOTOS PNG
            pathname = TDPath.getSurveyPhotoDir( info.surveyName ); // FIXME need survey dir
            TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getSurveyPngFile( info.surveyName, ze.getName() );
          } else if ( ze.getName().equals( "points.zip" ) ) { // POINTS
            if ( uncompressSymbols( zin, TDPath.getSymbolPointDirname(), "p_" ) ) {
              BrushManager.reloadPointLibrary( app, app.getResources(), false ); // TDSKETCH
            }
          } else if ( ze.getName().equals( "lines.zip" ) ) { // LINES
            if ( uncompressSymbols( zin, TDPath.getSymbolLineDirname(), "l_" ) ) {
              BrushManager.reloadLineLibrary( app.getResources(), false ); // TDSKETCH
            }
          } else if ( ze.getName().equals( "areas.zip" ) ) { // AREAS
            if ( uncompressSymbols( zin, TDPath.getSymbolAreaDirname(), "a_" ) ) {
              BrushManager.reloadAreaLibrary( app.getResources(), false ); // TDSKETCH
            }
          } else {
            // info.setError( ERR_FILE ); // log and continue
            TDLog.e("ZIP 7 unexpected file type " + ze.getName() );
            // pathname = null; // already null
          }
          if ( pathname != null ) {
            TDPath.checkPath( pathname );
            FileOutputStream fout = TDFile.getFileOutputStream( pathname );
            int size = decompressEntry( zin, ze, fout );
            // TDLog.Log( TDLog.LOG_ZIP, "Unzip file \"" + pathname + "\" size " + size );
            // TDLog.v( "ZIP 7 file " + pathname + " size " + size );
            fout.close();
            if ( size > 0 ) {
              if ( sql ) {
                // TDLog.Log( TDLog.LOG_ZIP, "Zip sqlfile \"" + pathname + "\" DB version " + info.dbVersion );
                // TDLog.v( "ZIP 7 sqlfile " + pathname + " DB version " + info.dbVersion );
                sql_success = ( app_data.loadFromFile( pathname, info.dbVersion ) >= 0 );
                TDFile.deleteFile( pathname );
              }
            } else {
              // info.setError( ERR_SIZE ); // log and continue
              TDFile.deleteFile( pathname );
              TDLog.e("ZIP 7 failed " + pathname + " ret " + size );
            }
          }
        }
      }
      zin.close();
    } catch ( FileNotFoundException e ) {
      // info.setError( ERR_FILE ); // log and contnue
      TDLog.e( "ZIP 7 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      // info.setError( ERR_IO ); // log and continue
      TDLog.e( "ZIP 7 IO: " + e.getMessage() );
    } catch ( ClassCastException e ) {
      // info.setError( ERR_CAST ); // log and continue
      TDLog.e( "ZIP 7 cast: " + e.getMessage() );
    }
    if ( info.error == ERR_OK ) {
      if ( ! sql_success ) {
        info.setError( ERR_SQL );
        TDLog.e( "ZIP 7 sql error" );
        // tell user that there was a problem
        return ERR_SQL;
      }
      if ( DataHelper.hasResetColor() ) info.error = ERR_OK_WITH_COLOR_RESET;
    }
    return info.error; // return error code (neg) or success (zero or positive)
  }

  /** check if manifest file is OK
   * @param app   application
   * @param fis   zip archive input stream
   * @param info  manifest info struct
   * @note called by MainWindow
   */
  static public int getOkManifest( TopoDroidApp app, InputStream fis, ManifestInfo info )
  {
    info.setError( ERR_UNKNOWN );
    ZipEntry ze;
    // mManifestPath = null;
    boolean missing = true; // missing manifest
    try {
      ZipInputStream zin = new ZipInputStream( fis );
      // int nr_entry = 0;
      while ( ( ze = zin.getNextEntry() ) != null ) {  // NOTE getNextEntry() throws ZipException if zip file entry name contains '..' or starts with '/'
        // TDLog.v( "ZIP get OK manifest: zentry name <" + ze.getName() + ">" );
        if ( ze.getName().toLowerCase( Locale.getDefault() ).equals( "manifest" ) ) {
          missing = false;
          // String pathname = TDPath.getManifestFile( );
          // TDLog.v( "OK manifest: pathname " + pathname + " entry \"" + ze.getName() + "\"");
          // FileOutputStream fout = TDFile.getFileOutputStream( pathname );
          ByteArrayOutputStream bout = new ByteArrayOutputStream();
          int size = decompressEntry( zin, ze, bout );
          // TDLog.v( "ZIP manifest: \"" + ze.getName() + "\" size " + size );
          if ( size > 0 ) {
            checkManifestFile( app, bout.toString(), info );
            // TDLog.v( "ZIP manifest [1]: \"" + ze.getName() + "\" size " + size + " ok " + info.error + " survey " + info.surveyName );
          } else {
            TDLog.e( "ZIP manifest: \"" + ze.getName() + "\" size " + size );
            // info.setError( ERR_FILE ); // log and continue
          }
          // TDFile.deleteFile( pathname );
          if ( info.error < 0 ) return info.error;
          // TDLog.Log( TDLog.LOG_ZIP, "un-archive manifest " + info.error );
          break;
        }
        zin.closeEntry();
      }
    } catch ( FileNotFoundException e ) {
      // info.setError( ERR_FILE ); // log and continue
      TDLog.e( "ZIP 11 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      // info.setError( ERR_IO ); // log and continue
      TDLog.e( "ZIP 11 IO error " + e.getMessage() );
    }
    // TDLog.v("ZIP 11 missing " + missing );
    if ( missing ) info.setError( ERR_MF_MISS );
    return info.error;
  }

  /** un-archive from an input stream
   * @param app    TopoDroid application
   * @param fis    input stream
   * @param info   manifest info, filled by the caller
   * When this method is called the manifest has been checked and is OK
   * This method sets the survey path by the passed survey-name at start, and resets it to null at the end
   */
  static public int unArchive( TopoDroidApp app, InputStream fis, ManifestInfo info )
  {
    info.setError( ERR_OK );
    boolean sql_success = false;
    String pathname;
    ZipEntry ze;
    DataHelper app_data = TopoDroidApp.mData;
    String survey_name = info.surveyName;
    if ( TDString.isNullOrEmpty( survey_name ) || TopoDroidApp.mData.hasSurveyName( survey_name ) ) {
      TDLog.e( "MANIFEST survey exists or empty: <" + survey_name + ">" );
      return ERR_SURVEY;
    }
    TDPath.setSurveyPaths( survey_name );
    try {
      // byte buffer[] = new byte[36768];
      // byte[] buffer = new byte[4096];

      // FileInputStream fis = TDFile.getFileInputStream( filename );
      
      ZipInputStream zin = new ZipInputStream( fis );
      // int nr_entry = 0;
      while ( ( ze = zin.getNextEntry() ) != null ) {  // NOTE getNextEntry() throws ZipException if zip file entry name contains '..' or starts with '/'
        // TDLog.v( "ZIP 8 entry " + ze.getName() ); // entry names do not have directory but only filename with extension
        // ++ nr_entry;
        if ( ze.isDirectory() ) {
          // TDLog.v( "ZIP 8 dir entry " + nr_entry + " \"" + ze.getName() + "\"");
          TDFile.makeTopoDroidDir( TDPath.getDirFile( ze.getName() ) );
        } else if ( ze.getName().equals( "manifest" ) ) {
          // TDLog.v( "ZIP 8 entry " + nr_entry + " \"manifest\": skipping ...");
          // skip
        } else {
          // TDLog.v( "ZIP 8 file entry " + nr_entry + " \"" + ze.getName() + "\"");
          boolean sql = false;
          pathname = null;
          if ( ze.getName().equals( "survey.sql" ) ) {
            pathname = TDPath.getSqlFile();
            sql = true;
          } else if ( ze.getName().endsWith( TDPath.TDR ) ) {
            pathname = TDPath.getTdrFile( ze.getName() );
          // } else if ( ze.getName().endsWith( TDPath.TDR3 ) ) {
          //   pathname = TDPath.getTdr3File( ze.getName() );
          } else if ( ze.getName().endsWith( TDPath.TXT ) ) {
            pathname = TDPath.getNoteFile( ze.getName() );
          } else if ( ze.getName().endsWith( ".wav" ) ) { // AUDIOS
            // TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getAudioFile( ze.getName() );
          } else if ( ze.getName().endsWith( ".jpg" ) ) { // PHOTOS JPEG
            // TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getJpgFile( ze.getName() );
          } else if ( ze.getName().endsWith( ".png" ) ) { // PHOTOS PNG
            // TDFile.makeTopoDroidDir( pathname );
            pathname = TDPath.getJpgFile( ze.getName() );
          } else if ( ze.getName().equals( "points.zip" ) ) { // POINTS
            if ( uncompressSymbols( zin, TDPath.getSymbolPointDirname(), "p_" ) ) {
              BrushManager.reloadPointLibrary( app, app.getResources(), false ); // TDSKETCH
            }
          } else if ( ze.getName().equals( "lines.zip" ) ) { // LINES
            if ( uncompressSymbols( zin, TDPath.getSymbolLineDirname(), "l_" ) ) {
              BrushManager.reloadLineLibrary( app.getResources(), false ); // TDSKETCH
            }
          } else if ( ze.getName().equals( "areas.zip" ) ) { // AREAS
            if ( uncompressSymbols( zin, TDPath.getSymbolAreaDirname(), "a_" ) ) {
              BrushManager.reloadAreaLibrary( app.getResources(), false ); // TDSKETCH
            }
          } else {
            // TDLog.e("unexpected file type " + ze.getName() );
            // pathname = null; // already null
          }
          if ( pathname != null ) {
            TDPath.checkPath( pathname );
            FileOutputStream fout = TDFile.getFileOutputStream( pathname );
            int size = decompressEntry( zin, ze, fout );
            // TDLog.Log( TDLog.LOG_ZIP, "Unzip file \"" + pathname + "\" size " + size );
            // TDLog.v( "Unzip file \"" + pathname + "\" size " + size );
            if ( size <= 0 ) {
              TDFile.deleteFile( pathname );
            } else {
              if ( sql ) {
                // TDLog.Log( TDLog.LOG_ZIP, "Zip sqlfile \"" + pathname + "\" DB version " + info.dbVersion );
                sql_success = ( app_data.loadFromFile( pathname, info.dbVersion ) >= 0 );
                if ( ! sql_success ) info.setError( ERR_SQL ); // ERR_NAME;
                TDFile.deleteFile( pathname );
              }
            }
          }
          zin.closeEntry();
        }
      }
      zin.close();
    } catch ( FileNotFoundException e ) {
      // info.setError( ERR_FILE );  // log and continue
      TDLog.e( "ZIP 8 file not found " + e.getMessage() );
    } catch ( IOException e ) {
      // info.setError( ERR_IO ); // log and continue
      TDLog.e( "ZIP 8 IO error " + e.getMessage() );
    } finally {
      TDPath.setSurveyPaths( null );
    }
    if ( info.error < 0 ) { // delete survey folder
      TDLog.e("TODO manifest result " + info.error );
    }
    // TDLog.v( "unarchive stream returns " + info.error );
    if ( info.error == ERR_OK ) {
      if ( sql_success  && DataHelper.hasResetColor() ) info.setError( ERR_OK_WITH_COLOR_RESET );
    } 
    return info.error; // return neg (failure) non-neg (success)
  }

}

