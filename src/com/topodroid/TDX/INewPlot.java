/* @file INewPlot.java
 *
 * @author marco corvi
 * @date may 2012
 *
 * @brief TopoDroid NewPlot interface
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

interface INewPlot 
{
  /** make a new plot
   * @param which     which plot? 0: only-plan, 1: only-profile, 2 (other): both
   * @param name      plot name
   * @param start     origin station
   * @param extended  whether the plot is extended profile
   * @param duplicate whether to duplicate the plot
   * @param azimuth   projection azimuth (for projected profile) ?
   * @param oblique   projection oblique angle (for projected profile) ?
   */
  void makeNewPlot( int which, String name, String start, boolean extended, boolean duplicate, int azimuth, int oblique );

  /* FIXME_SKETCH_3D *
  void makeNewSketch3d(  String name, String start, String next );
   * END_SKETCH_3D */

  /** @return true if the specified plot exists already
   * @param name   plot name
   */
  boolean hasSurveyPlot( String name );

  /** @return true if the specified station exists already
   * @param start   station name
   */
  boolean hasSurveyStation( String start );

  void doProjectionDialog( int which, String name, String start ); // FIXME_WHICH
}


