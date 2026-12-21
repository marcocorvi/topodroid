/** @file ConvexHullComputer.java
 *
 *e @author marco corvi
 * @date nov 2011
 *
 * @brief Cave3D  convex hull model computer
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.algo.cw;

import com.topodroid.TDX.TglParser;
import com.topodroid.TDX.GlModel;
import com.topodroid.TDX.Cave3DShot;
import com.topodroid.TDX.Cave3DStation;
import com.topodroid.TDX.TopoDroidApp;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDAnalytics;

import java.util.List;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Map;
import java.util.IdentityHashMap;

public class ConvexHullComputer
{
  TglParser mParser;
  List<Cave3DShot> mShots;
  ArrayList<CWConvexHull> mWalls;
  ArrayList<CWBorder> mBorders;

  /** cstr
   * @param parser    model parser
   * @param shots     model shots
   */
  public ConvexHullComputer( TglParser parser, List<Cave3DShot> shots )
  {
    mParser  = parser;
    mShots   = shots;
    mWalls   = new ArrayList< CWConvexHull >();
    mBorders = new ArrayList< CWBorder >();
  }

  // boolean hasWalls() { return mWalls != null; }

  /** @return the list of the convex-hulls
   */
  public ArrayList<CWConvexHull> getWalls()   { return mWalls; }

  /** @return the list of the borders
   */
  public ArrayList<CWBorder>     getBorders() { return mBorders; }

  /** @return the number of convex-hulls
   */
  public int getWallsSize()   { return mWalls.size(); }

  /** @return the number of borders
   */
  public int getBordersSize() { return mBorders.size(); }

  /** add a shot to a station index (Danny Liebermann)
   * @param index   station index
   * @param station station
   * @param shot    shot
   */
  private static void addShotToIndex(
          Map<Cave3DStation, List<Cave3DShot>> index,
          Cave3DStation station,
          Cave3DShot shot
  ) {
    List<Cave3DShot> list = index.get(station);
    if (list == null) {
      list = new ArrayList<>();
      index.put(station, list);
    }
    list.add(shot);
  }

  /** @return a station shot-list (or an empty collection) (Danny Liebermann)
   * @param index    station index
   * @param station  station
   */
  private static List<Cave3DShot> getIndexedShots(
          Map<Cave3DStation, List<Cave3DShot>> index, Cave3DStation station)
  {
    List<Cave3DShot> list = index.get(station);
    return list == null ? Collections.emptyList() : list;
  }

  /** compute the walls model
   */
  public boolean computeWalls( )
  {
    TopoDroidApp.updateAnalytic( TDAnalytics.WALL_CW );
    // Index legs and splays by station to avoid repeated full-list scans. (Danny Liebermnn)
    // Use identity-based keys to preserve the original station comparisons (==).
    Map<Cave3DStation, List<Cave3DShot>> legsByStation = new IdentityHashMap<>();
    Map<Cave3DStation, List<Cave3DShot>> splaysByStation = new IdentityHashMap<>();
    for ( Cave3DShot shot : mParser.getShots() ) {
      addShotToIndex( legsByStation, shot.from_station, shot );
      // Avoid indexing self-loop legs twice.
      if ( shot.from_station != shot.to_station ) {
        addShotToIndex( legsByStation, shot.to_station, shot );
      }
    }
    for ( Cave3DShot splay : mParser.getSplays() ) {
      addShotToIndex( splaysByStation, splay.from_station, splay );
    }

    for ( Cave3DShot sh : mShots ) {
      Cave3DStation sf = sh.from_station;
      Cave3DStation st = sh.to_station;
      if ( sf != null && st != null ) {
	    // use the station index (Danny Liebermann)
        ArrayList< Cave3DShot > legs1   = mParser.getLegsAt( sf, st, getIndexedShots( legsByStation, sf ) );
        ArrayList< Cave3DShot > legs2   = mParser.getLegsAt( st, sf, getIndexedShots( legsByStation, st ) );
        ArrayList< Cave3DShot > splays1 = new ArrayList<>( getIndexedShots( splaysByStation, sf ) );
        ArrayList< Cave3DShot > splays2 = new ArrayList<>( getIndexedShots( splaysByStation, st ) );
        // TDLog.v( "CW-Hull splays at " + sf.name + " " + splays1.size() + " at " + st.name + " " + splays2.size() );
        // if ( splays1.size() > 0 && splays2.size() > 0 )
        {
          try {
            CWConvexHull cw = new CWConvexHull( );
            cw.create( legs1, legs2, splays1, splays2, sf, st, GlModel.mAllSplay );
            // TODO make convex-concave hull
            mWalls.add( cw );
          } catch ( RuntimeException e ) {
            TDLog.e( "CW-Hull compute walls: " + e.getMessage() );
            return false;
          }
        }
      }
    }
    // TDLog.v( "CW-Hull done. split triangles " + GlModel.mSplitTriangles );

    // for ( CWConvexHull cv : mWalls ) cv.randomizePoints( 0.1f );
    if ( GlModel.mSplitTriangles ) {
      // synchronized( paths_borders )
      {
        // TDLog.v( "CW-Hull borders. nr walls " + mWalls.size() );
        for ( int k1 = 0; k1 < mWalls.size(); ++ k1 ) {
          CWConvexHull cv1 = mWalls.get( k1 );
          for ( int k2 = k1+1; k2 < mWalls.size(); ++ k2 ) {
            CWConvexHull cv2 = mWalls.get( k2 );
            if ( cv1.mFrom == cv2.mFrom || cv1.mFrom == cv2.mTo || cv1.mTo == cv2.mFrom || cv1.mTo == cv2.mTo ) {
              CWBorder cwb = new CWBorder( cv1, cv2, 0.00001f );
              if ( cwb.makeBorder( ) ) {
                mBorders.add( cwb );
                cwb.splitCWTriangles();
              }
            }
          }
        }
        // TDLog.v( "CW-Hull borders done, nr borders " + mBorders.size() );
      }
    }
    return true;
  }

  /** @return the estimate of the volume of the model
   */
  public double getVolume()
  {
    double vol = 0;
    for ( CWConvexHull cw : mWalls ) {
      vol += cw.getVolume();
    }
    for ( CWBorder cb : mBorders ) {
      vol -= cb.getVolume();
    }
    return vol / 6;
  }

}
