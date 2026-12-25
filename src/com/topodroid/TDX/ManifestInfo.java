/* @file ManifestInfo.java
 *
 * @author marco corvi
 * @date dec 2026
 *
 * @brief TopoDroid survey archiver manifst info
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

public class ManifestInfo
{ 
  public int error = 0; // this is equal to Archiver.ERR_OK;
  public int dbVersion = 0;
  public String surveyName = null;

  public ManifestInfo( int err ) { error = err; }

  public ManifestInfo() { error = 0; } 

  void setError( int err ) { error = err; }
}
