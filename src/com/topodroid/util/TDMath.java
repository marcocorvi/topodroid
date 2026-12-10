/* @file TDMath.java
 *
 * @author marco corvi
 * @date jan 2014
 *
 * @grief math utilities
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.util;

import java.lang.Math;

public class TDMath
{
  static final public float M_PI  = (float)Math.PI;     // 3.1415926536f;
  static final public float M_2PI = (2*M_PI); // 6.283185307f; 
  static final public float M_PI2 = M_PI/2;        // Math.PI/2
  static final public float M_PI4 = M_PI/4;        // Math.PI/4
  static final public float M_PI8 = M_PI/8;        // Math.PI/8
  static final public float RAD2DEG = (180.0f/M_PI);
  static final public float DEG2RAD = (M_PI/180.0f);

  static public float abs( float x )   { return Math.abs(x); }
  static public float cos( float x )   { return (float)Math.cos( x ); }
  static public float cosd( float xd ) { return (float)Math.cos( xd * DEG2RAD ); }
  static public float sin( float x )   { return (float)Math.sin( x ); }
  static public float sind( float xd ) { return (float)Math.sin( xd * DEG2RAD ); }
  static public float atan2( float y, float x ) { return (float)( Math.atan2( y, x ) ); }
  static public float atan2d( float y, float x ) { return (float)( RAD2DEG * Math.atan2( y, x ) ); }
  static public float acos( float x )   { return (float)( Math.acos( x ) ); }
  static public float acosd( float x )  { return (float)( RAD2DEG * Math.acos( x ) ); }
  static public float asind( float x )  { return (float)( RAD2DEG * Math.asin( x ) ); }
  static public float atand( float x )  { return (float)( RAD2DEG * Math.atan( x ) ); }
  static public float sqrt( float x )   { return (float)Math.sqrt( x ); }
  static public float pow( float x, float y ) { return (float)Math.pow( x, y ); }

  static public double cosD(  double x  ) { return Math.cos( x ); }
  static public double cosDd( double xd ) { return Math.cos( xd * DEG2RAD ); }
  static public double sinD(  double x  ) { return Math.sin( x ); }
  static public double sinDd( double xd ) { return Math.sin( xd * DEG2RAD ); }
  static public double atan2D(  double y, double x ) { return Math.atan2( y, x ); }
  static public double atan2Dd( double y, double x ) { return RAD2DEG * Math.atan2( y, x ); }
  static public double acosD( double x )   { return Math.acos( x ); }
  static public double acosDd( double x )  { return RAD2DEG * Math.acos( x ); }
  static public double asinDd( double x )  { return RAD2DEG * Math.asin( x ); }

  static public float atan2F(  double y, double x ) { return (float)Math.atan2( y, x ); }
  static public float atan2Fd( double y, double x ) { return (float)( RAD2DEG * Math.atan2( y, x ) ); }
  static public float sqrtF( double x )   { return (float)Math.sqrt( x ); }

  /** @return sqrt(a^2 + b^2) without under/overflow. - from Jama lib
   * @param a  a
   * @param b  b
   * @note used by Eigenvalue
   */
  static public float hypot( float a, float b )
  {
    float r;
    if ( abs(a) > abs(b) ) {
       r = b/a;
       r = abs(a) * sqrt(1+r*r);
    } else if (b != 0) {
       r = a/b;
       r = abs(b) * sqrt(1+r*r);
    } else {
       r = 0;
    }
    return r;
  }

  static public float averageDegrees( float d1, float d2 )
  {
    if ( Math.abs( d1 - d2 ) < 180 ) return (d1 + d2)/2;
    return in360( (d1 + 360 + d2)/2 );
  }

  /** @return the difference between two angles [degrees]
   * @param a1   first angle [deg.]
   * @param a2   second angle [deg.]
   */
  static public float angleDifference( float a1, float a2 )
  {
    float diff = Math.abs( a1 - a2 );
    return ( diff > 180 )? 360 - diff : diff;
  }
  
  /** @return the value of an angle mod(360)
   * @param f  angle [deg.]
   */
  static public int in360( int f )
  {
    while ( f >= 360 ) f -= 360;
    while ( f < 0 )    f += 360;
    return f;
  }

  /** @return the value of an angle mod( 2 PI )
   * @param x  angle [radians]
   */
  static public double in2PI( double x )
  { 
    while ( x >= 2*Math.PI ) x -= 2*Math.PI;
    while ( x < 0 ) x += 2*Math.PI;
    return x;
  } 

  /** @return the value of an angle mod(360)
   * @param f  angle [deg.]
   */
  static public float in360( float f )
  {
    while ( f >= 360 ) f -= 360;
    while ( f < 0 )    f += 360;
    return f;
  }

  /** @return the value of an angle mod(360)
   * @param f  angle [deg.]
   */
  static public double in360( double f )
  {
    while ( f >= 360 ) f -= 360;
    while ( f < 0 )    f += 360;
    return f;
  }

  /** @return angle + 90 mod(360)
   * @param a  angle [deg.]
   */
  static public float add90( float a )
  {
    a += 90;
    if ( a >= 360 ) a -= 360;
    return a;
  }

  /** @return angle + 180 mod(360)
   * @param a  angle [deg.]
   */
  static public int add180( int a )
  {
    a += 180;
    if ( a >= 360 ) a -= 360;
    return a;
  }

  /** @return angle + 180 mod(360)
   * @param a  angle [deg.]
   */
  static public float add180( float a )
  {
    a += 180;
    if ( a >= 360 ) a -= 360;
    return a;
  }

  /** @return angle + 180 mod(360)
   * @param a  angle [deg.]
   */
  static public double add180( double a )
  {
    a += 180;
    if ( a >= 360 ) a -= 360;
    return a;
  }

  /** @return angle - 90 mod(360)
   * @param a  angle [deg.]
   */
  static public float sub90( float a )
  {
    a -= 90;
    if ( a < 0 ) a += 360;
    return a;
  }

  /** @return the value of an angle that is closest to another angle [degrees]
   * @param f   angle
   * @param f0  the other angle
   */
  static public float around( float f, float f0 ) 
  {
    if ( f - f0 > 180 ) return f - 360;
    if ( f0 - f > 180 ) return f + 360;
    return f;
  }

  /** @return conversion from degrees to slope (in 1 .. 100)
   * @param deg   angle [deg.]
   */
  static public float degree2slope( float deg ) { return (float)(100 * Math.tan( deg * DEG2RAD ) ); }

  /** @return conversion from slope to degrees
   * @param slp   slope, in 1 .. 100
   */
  static public float slope2degree( float slp ) { return (float)( Math.atan( slp/100 ) * RAD2DEG ); }

  /** orthonormalize a 3x3 matrix which is almost orthonormal
   * @param R   3x3 matrix
   * @param eps terminate when every change is smaller than eps
   * @param max maximum number of iterations
   * @return true if successful
   */
  static public boolean orthonormalize3( float[] R, float eps, int max )
  {
    float delta = 0;
    for (int iter = 0; iter < max; ++iter ) {
      delta = 0;
      for (int i=0; i<3; ++i ) { // orthogonalize
        int ii = i * 3;
        int i13 = 3*( (i+1)%3 );
        int i23 = 3*( (i+2)%3 );
        for (int j=0; j<3; ++j ) {
          int j1 = (j+1)%3;
          int j2 = (j+2)%3;
  	  float v = R[i13+j1]*R[i23+j2] - R[i13+j2]*R[i23+j1];
  	  delta += abs( v - R[ii+j] );
  	  R[ii+j] = ( v + R[ii+j] )/2;
        }
      }
      for (int i=0; i<3; ++i ) { // normalize
        int ii = i * 3;
        float s = 0;
        for (int j=0; j<3; ++j ) s += R[ii+j] * R[ii+j];
        s = 1.0f / sqrt(s);
        delta += abs( 1 - s );
        for (int j=0; j<3; ++j ) R[ii+j] *= s;
      }
      if ( delta < eps ) return true;
    }
    return false;
  }

}
