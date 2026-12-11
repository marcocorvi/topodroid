/* @file Autocalib.java
 *
 * @author marco corvi
 * @date sept 2014
 *
 * @brief TopoDroid autocalibration 
 *
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 * The autocalibration is associated to a device.
 */
package com.topodroid.dev;

import com.topodroid.math.TDVector;
import com.topodroid.util.TDMath;
import com.topodroid.util.TDUtil;
import com.topodroid.TDX.DBlock;
import com.topodroid.TDX.DataHelper;

public class Autocalib
{
  final static private int N32 = 32; // number of data slots

  /** data slot
   */
  class AutocalibData extends TDVector
  {
    long mSplayId; // splay shot id

    AutocalibData( float xx, float yy, float zz ) 
    {
      super( xx, yy, zz );
      mSplayId = -1L;
    }

    // double distance2( float xx, float yy, float zz )
    // {
    //   xx -= x;
    //   yy -= y;
    //   zz -= z;
    //   return xx*xx + yy*yy + zz*zz;
    // }

    float cosAngle( float xx, float yy, float zz ) { return x * xx + y * yy + z * zz; }
      
  }

  private AutocalibData[] mData = null; // data slots
  private String mDevice;               // device MAC address - must not be null

  public Autocalib( String device )
  { 
    mDevice = device;
    assert( device != null );
    mData = new AutocalibData[N32];
    int k = 0;
    mData[k++] = new AutocalibData(  0.0000f,   0.5257f,   0.8507f );
    mData[k++] = new AutocalibData(  0.0000f,  -0.5257f,   0.8507f );
    mData[k++] = new AutocalibData(  0.0000f,   0.5257f,  -0.8507f );
    mData[k++] = new AutocalibData(  0.0000f,  -0.5257f,  -0.8507f );
    mData[k++] = new AutocalibData(  0.8507f,   0.0000f,   0.5257f );
    mData[k++] = new AutocalibData(  0.8507f,   0.0000f,  -0.5257f );
    mData[k++] = new AutocalibData( -0.8507f,   0.0000f,   0.5257f );
    mData[k++] = new AutocalibData( -0.8507f,   0.0000f,  -0.5257f );
    mData[k++] = new AutocalibData(  0.5257f,   0.8507f,   0.0000f );
    mData[k++] = new AutocalibData( -0.5257f,   0.8507f,   0.0000f );
    mData[k++] = new AutocalibData(  0.5257f,  -0.8507f,   0.0000f );
    mData[k++] = new AutocalibData( -0.5257f,  -0.8507f,   0.0000f );
    mData[k++] = new AutocalibData(  0.3568f,   0.0000f,   0.9342f );
    mData[k++] = new AutocalibData( -0.3568f,   0.0000f,   0.9342f );
    mData[k++] = new AutocalibData(  0.5774f,   0.5774f,   0.5774f );
    mData[k++] = new AutocalibData( -0.5774f,   0.5774f,   0.5774f );
    mData[k++] = new AutocalibData(  0.0000f,   0.9342f,   0.3568f );
    mData[k++] = new AutocalibData(  0.5774f,  -0.5774f,   0.5774f );
    mData[k++] = new AutocalibData( -0.5774f,  -0.5774f,   0.5774f );
    mData[k++] = new AutocalibData(  0.0000f,  -0.9342f,   0.3568f );
    mData[k++] = new AutocalibData(  0.3568f,   0.0000f,  -0.9342f );
    mData[k++] = new AutocalibData( -0.3568f,   0.0000f,  -0.9342f );
    mData[k++] = new AutocalibData(  0.5774f,   0.5774f,  -0.5774f );
    mData[k++] = new AutocalibData( -0.5774f,   0.5774f,  -0.5774f );
    mData[k++] = new AutocalibData(  0.0000f,   0.9342f,  -0.3568f );
    mData[k++] = new AutocalibData(  0.5774f,  -0.5774f,  -0.5774f );
    mData[k++] = new AutocalibData( -0.5774f,  -0.5774f,  -0.5774f );
    mData[k++] = new AutocalibData(  0.0000f,  -0.9342f,  -0.3568f );
    mData[k++] = new AutocalibData(  0.9342f,   0.3568f,   0.0000f );
    mData[k++] = new AutocalibData(  0.9342f,  -0.3568f,   0.0000f );
    mData[k++] = new AutocalibData( -0.9342f,   0.3568f,   0.0000f );
    mData[k++] = new AutocalibData( -0.9342f,  -0.3568f,   0.0000f );
  }

  /** @return the device (MAC address) of this autocalibration
   */
  public String getDevice() { return mDevice; }
  
  /** reset the array of data slots to empty
   */  
  public void resetData()
  { 
    for ( int k=0; k<N32; ++k ) mData[k].mSplayId = -1L;
  }

  /** @return the number of filled data slots
   */
  public int getDataCount() 
  {
    int ret = 0;
    for ( int k=0; k<N32; ++k ) if ( mData[k].mSplayId >= 0 ) ++ret;
    return ret;
  }

  /** insert a shot in a data slot - only the shot id is stored
   * @param blk shot data
   */
  public boolean insertData( DBlock blk )
  {
    if ( ! mDevice.equals( blk.getAddress() ) ) return false;
    int k = closestData( blk );
    if ( k >= 0 ) {
      mData[k].mSplayId = blk.mId;
    }
    return true;
  }

  private int closestData( DBlock blk )
  {
    float z = TDMath.sind( blk.mClino );
    float h = TDMath.cosd( blk.mClino );
    float x = h * TDMath.cosd( blk.mBearing );
    float y = h * TDMath.sind( blk.mBearing );
    float cmax = -4;
    int   kmax = -1;
    for ( int k=0; k<N32; ++k ) {
      float c = mData[k].cosAngle( x, y, z );
      if ( c > cmax ) { 
        cmax = c;
        kmax = k;
      }
    }
    return ( cmax > 0 )? kmax : -1;
  }

  /**
   * @param set   sensor set
   */
  public boolean compute( int set, DataHelper data, long sid )
  {
    if ( getDataCount() < N32 ) return false;
    TDVector[] g1 = new TDVector[N32];
    TDVector[] m1 = new TDVector[N32];
    TDVector[] g2 = new TDVector[N32];
    TDVector[] m2 = new TDVector[N32];
    long[] v1 = new long[6];
    long[] v2 = new long[6];
    for ( int k=0; k<N32; ++k ) {
      if ( ! data.selectShotRawData( mData[k].mSplayId, sid, v1 ) ) return false;
      for ( int j = 0; j<6; ++j ) {
        v2[j] = v1[j] & 0xffff; // java longs range -2^63 .. +2^63-1
        v1[j] = v1[j] >> 16;
        v1[j] = ( v1[j] > TDUtil.ZERO ) ? v1[j] - TDUtil.NEG : v1[j];
        v2[j] = ( v2[j] > TDUtil.ZERO ) ? v2[j] - TDUtil.NEG : v2[j];
      }
      g1[k] = new TDVector( v1[0]/TDUtil.FV, v1[1]/TDUtil.FV, v1[2]/TDUtil.FV );
      m1[k] = new TDVector( v1[3]/TDUtil.FV, v1[4]/TDUtil.FV, v1[6]/TDUtil.FV );
      g2[k] = new TDVector( v2[0]/TDUtil.FV, v2[1]/TDUtil.FV, v2[2]/TDUtil.FV );
      m2[k] = new TDVector( v2[3]/TDUtil.FV, v2[4]/TDUtil.FV, v2[6]/TDUtil.FV );
    }
    // TODO compute ellipsoid fitting matrices and offsets
    return true;
  }
}
