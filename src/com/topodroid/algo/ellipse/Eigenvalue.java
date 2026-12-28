/* @file Eigenvalue.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief Eigenvalue - this code is taken from Jama
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.algo.ellipse;

import com.topodroid.util.TDMath;

/** Eigenvalues and eigenvectors of a real matrix. 
<P>
    If A is symmetric, then A = V * D * V' where the eigenvalue matrix D is diagonal and the eigenvector matrix V is orthogonal ( V*V' = I )
    Thus A * V = V * D * V' * V = V * D
       A * | v11 v12 | = | v11 d1   v12 d2 |
           | v21 v22 |   | v21 d1   v22 d2 |
    eigenvectors are the column of the matrix V
<P>
    If A is not symmetric, then the eigenvalue matrix D is block diagonal
    with the real eigenvalues in 1-by-1 blocks 
    and any complex eigenvalues, lambda + i*mu, in 2-by-2 blocks, [ lambda, mu; -mu, lambda ].
    The columns of V represent the eigenvectors in the sense that A*V = V*D,
       A * | v11 v12 | = | v11   v12 | * |  L  M | = | v11 L - v12 M    v11 M + v12 L |
           | v21 v22 |   | v21   v22 |   | -M  L |   | v21 L - v22 M    v21 M + v22 L |
    The matrix V may be badly conditioned, or even singular, so the validity of the equation A = V*D*inverse(V) depends upon V.cond().
**/

public class Eigenvalue
{
  private final static float EPSILON    =  0.00000001f;
  private final static float MATLAB     =  0.964f;
  private final static float WIKINSON_1 =  0.75f;
  private final static float WIKINSON_2 = -0.4375f;
  private final static int MATLAB_ITER   = 30;
  private final static int WITIKSON_ITER = 10;

  private int n; // square matrix dimension

  private boolean issymmetric; // symmetric flag
  private float[] d;    // storage of eigenvalues (real)
  private float[] e;    // storage of eigenvalues (imag)
  private float[][] V;  // storage of eigenvetors: vec[i] = V[.][i] the i-th column
  private float[][] H;  // nonsymmetric Hessenberg form
  private float[] ort;  // work storage for nonsymmetric algorithm

  /** Symmetric Householder reduction to tridiagonal form.
   *  This is derived from the Algol procedures tred2 by Bowdler, Martin, Reinsch, and Wilkinson,
   *  Handbook for *  Auto. Comp., Vol.ii-Linear Algebra, and the corresponding Fortran subroutine in EISPACK.
   */
  private void tred2 ()
  {
    for ( int j = 0; j < n; ++j ) d[j] = V[n-1][j];
    for ( int i = n-1; i > 0; --i ) { // Householder reduction to tridiagonal form.
      float scale = 0; // Scale to avoid under/overflow.
      float h = 0;
      for ( int k = 0; k < i; ++k ) scale = scale + Math.abs(d[k]);
      if (scale == 0) {
        e[i] = d[i-1];
        for ( int j = 0; j < i; ++j ) {
          d[j]    = V[i-1][j];
          V[i][j] = 0;
          V[j][i] = 0;
        }
      } else { // Generate Householder vector.
        for ( int k = 0; k < i; ++k ) {
          d[k] /= scale;
          h    += d[k] * d[k];
        }
        float f = d[i-1];
        float g = TDMath.sqrt(h);
        if ( f > 0 ) g = -g;
        e[i]   = scale * g;
        h      = h - f * g;
        d[i-1] = f - g;
        for ( int j = 0; j < i; ++j ) e[j] = 0;
        for ( int j = 0; j < i; ++j ) { // Apply similarity transformation to remaining columns.
          f       = d[j];
          V[j][i] = f;
          g       = e[j] + V[j][j] * f;
          for ( int k = j+1; k <= i-1; ++k ) {
            g    += V[k][j] * d[k];
            e[k] += V[k][j] * f;
          }
          e[j] = g;
        }
        f = 0;
        for ( int j = 0; j < i; ++j ) {
          e[j] /= h;
          f    += e[j] * d[j];
        }
        float hh = f / (h + h);
        for ( int j = 0; j < i; ++j ) e[j] -= hh * d[j];
        for ( int j = 0; j < i; ++j ) {
          f = d[j];
          g = e[j];
          for ( int k = j; k <= i-1; ++k ) V[k][j] -= (f * e[k] + g * d[k]);
          d[j]    = V[i-1][j];
          V[i][j] = 0;
        }
      }
      d[i] = h;
    }
    for ( int i = 0; i < n-1; ++i ) { // Accumulate transformations.
      V[n-1][i] = V[i][i];
      V[i][i]   = 1;
      float h  = d[i+1];
      if ( h != 0 ) {
        for ( int k = 0; k <= i; ++k ) d[k] = V[k][i+1] / h;
        for ( int j = 0; j <= i; ++j ) {
          float g = 0;
          for ( int k = 0; k <= i; ++k ) g += V[k][i+1] * V[k][j];
          for ( int k = 0; k <= i; ++k ) V[k][j] -= g * d[k];
        }
      }
      for ( int k = 0; k <= i; ++k ) V[k][i+1] = 0;
    }
    for ( int j = 0; j < n; ++j ) {
      d[j]      = V[n-1][j];
      V[n-1][j] = 0;
    }
    V[n-1][n-1] = 1;
    e[0]        = 0;
  } 

  /** Symmetric tridiagonal QL algorithm.
   *  This is derived from the Algol procedures tql2, by Bowdler, Martin, Reinsch, and Wilkinson,
   *  Handbook for Auto. Comp., Vol.ii-Linear Algebra, and the corresponding Fortran subroutine in EISPACK.
   */
  private void tql2 () 
  {
    for ( int i = 1; i < n; ++i ) e[i-1] = e[i];
    e[n-1]     = 0;
    float f    = 0;
    float tst1 = 0;
    for ( int l = 0; l < n; ++l ) { // Find small subdiagonal element
      tst1 = Math.max(tst1,Math.abs(d[l]) + Math.abs(e[l]));
      int m = l;
      while ( m < n ) {
         if ( Math.abs(e[m]) <= EPSILON*tst1 ) break;
         m++;
      }
      // If m == l, d[l] is an eigenvalue, otherwise, iterate.
      if ( m > l ) {
        int iter = 0;
        do {
          iter = iter + 1;  // (Could check iteration count here.)
          float g = d[l]; // Compute implicit shift
          float p = (d[l+1] - g) / (2 * e[l]);
          float r = TDMath.hypot( p, 1 );
          if ( p < 0 ) r = -r;
          d[l]   = e[l] / (p + r);
          d[l+1] = e[l] * (p + r);
          float dl1 = d[l+1];
          float h   = g - d[l];
          for ( int i = l+2; i < n; ++i ) d[i] -= h;
          f += h;
          p  = d[m]; // Implicit QL transformation.
          float c   = 1;
          float c2  = c;
          float c3  = c;
          float el1 = e[l+1];
          float s   = 0;
          float s2  = 0;
          for ( int i = m-1; i >= l; --i ) {
            c3 = c2;
            c2 = c;
            s2 = s;
            g  = c * e[i];
            h  = c * p;
            r  = TDMath.hypot( p, e[i] );
            e[i+1] = s * r;
            s      = e[i] / r;
            c      = p / r;
            p      = c * d[i] - s * g;
            d[i+1] = h + s * (c * g + s * d[i]);
            for ( int k = 0; k < n; ++k ) { // Accumulate transformation.
              h         = V[k][i+1];
              V[k][i+1] = s * V[k][i] + c * h;
              V[k][i]   = c * V[k][i] - s * h;
            }
          }
          p    = -s * s2 * c3 * el1 * e[l] / dl1;
          e[l] = s * p;
          d[l] = c * p;
        } while ( Math.abs(e[l]) > EPSILON*tst1 ); // Check for convergence.
      }
      d[l] = d[l] + f;
      e[l] = 0;
    }
    for (int i = 0; i < n-1; i++) { // Sort eigenvalues and corresponding vectors.
      int k    = i;
      float p = d[i];
      for ( int j = i+1; j < n; ++j ) {
        if ( d[j] < p ) {
          k = j;
          p = d[j];
        }
      }
      if ( k != i ) {
        d[k] = d[i];
        d[i] = p;
        for ( int j = 0; j < n; ++j ) { // swapCols( V, i, k );
          p       = V[j][i];
          V[j][i] = V[j][k];
          V[j][k] = p;
        }
      }
    }
  }

  /** Nonsymmetric reduction to Hessenberg form.
   *  This is derived from the Algol procedures orthes and ortran, by Martin and Wilkinson,
   *  Handbook for Auto. Comp., Vol.ii-Linear Algebra, and the corresponding Fortran subroutines in EISPACK.
   */
  private void orthes () 
  {
    int low  = 0;
    int high = n-1;
    for ( int m = low+1; m <= high-1; ++m ) {
      float scale = 0; // Scale column.
      for ( int i = m; i <= high; ++i ) scale = scale + Math.abs(H[i][m-1]);
      if ( scale != 0 ) { // Compute Householder transformation.
        float h = 0;
        for ( int i = high; i >= m; --i ) {
          ort[i]  = H[i][m-1]/scale;
          h      += ort[i] * ort[i];
        }
        float g = TDMath.sqrt(h);
        if ( ort[m] > 0 ) g = -g;
        h      = h - ort[m] * g;
        ort[m] = ort[m] - g;
        for ( int j = m; j < n; ++j ) { // Apply Householder similarity transformation:  H = (I-u*u'/h)*H*(I-u*u')/h)
          float f = 0;
          for ( int i = high; i >= m; --i ) f += ort[i] * H[i][j]; // F = ort[] * H[][.] / h
          f /= h;
          for ( int i = m; i <= high; ++i ) H[i][j] -= f * ort[i];
        }
        for ( int i = 0; i <= high; ++i ) {
          float f = 0;
          for ( int j = high; j >= m; --j ) f += ort[j]*H[i][j];
          f /= h;
          for ( int j = m; j <= high; ++j ) H[i][j] -= f*ort[j];
        }
        ort[m] = scale*ort[m];
        H[m][m-1] = scale*g;
      }
    }
    for ( int i = 0; i < n; ++i ) { // Accumulate transformations (Algol's ortran).
       for (int j = 0; j < n; j++) V[i][j] = (i == j ? 1 : 0);
    }
    for ( int m = high-1; m >= low+1; --m ) {
      if ( H[m][m-1] != 0 ) {
        for ( int i = m+1; i <= high; ++i ) ort[i] = H[i][m-1];
        for ( int j = m; j <= high; ++j ) {
          float g = 0;
          for ( int i = m; i <= high; ++i ) g += ort[i] * V[i][j];
          g = (g / ort[m]) / H[m][m-1]; // Double division avoids possible underflow
          for ( int i = m; i <= high; ++i ) V[i][j] += g * ort[i];
        }
      }
    }
  }


  // Complex scalar division.
  // private transient float cdivr, cdivi;

  /** perform division of complex numbers
   * @param xr   numerator (real)
   * @param xi   numerator (imag)
   * @param xr   denominator (real)
   * @param yi   denominator (imag)
   * @param res  array for result
   * @param k    result is stored at (k-1, k)
   * @note result stored in cdivr, cdivi
   */
  private void cdiv( float xr, float xi, float yr, float yi, float[] res, int k ) 
  {
    float r,d;
    if ( Math.abs(yr) > Math.abs(yi) ) {
       r = yi/yr;
       d = yr + r*yi;             // D = Yr + Yi^2/Yr = |Y|^2 / Yr
       res[k-1] = (xr + r*xi)/d;  // Cr = ( Xr * Yr + Xi * Yi ) / |Y|^2
       res[k]   = (xi - r*xr)/d;  // Ci = ( Xi * Yr - Xr * Yi ) / |Y|^2
    } else {
       r = yr/yi;
       d = yi + r*yr;
       res[k-1] = (r*xr + xi)/d;
       res[k]   = (r*xi - xr)/d;
    }
  }


  /** Nonsymmetric reduction from Hessenberg to real Schur form.
   *  This is derived from the Algol procedure hqr2, by Martin and Wilkinson, Handbook for Auto. Comp.,
   * Vol.ii-Linear Algebra, and the corresponding Fortran subroutine in EISPACK.
   */
  private void hqr2 ()
  {
    int nn = this.n; // Initialize
    int n = nn-1;
    int low = 0;
    int high = nn-1;
    float exshift = 0;
    float p=0, q=0, r=0, s=0, z=0, t, w, x, y;
    float norm = 0; // Store roots isolated by balanc and compute matrix norm
    for ( int i = 0; i < nn; ++i ) {
      if ( i < low | i > high ) {
        d[i] = H[i][i];
        e[i] = 0;
      }
      for ( int j = Math.max(i-1, 0); j < nn; ++j ) norm = norm + Math.abs(H[i][j]);
    }
    int iter = 0; // Outer loop over eigenvalue index
    while (n >= low) {
      int l = n; // Look for single small sub-diagonal element
      while ( l > low ) {
        s = Math.abs( H[l-1][l-1] ) + Math.abs( H[l][l] );
        if ( s == 0 ) s = norm;
        if ( Math.abs(H[l][l-1]) < EPSILON * s ) break;
        l--;
      }
      if ( l == n ) { // Check for convergence - One root found
        H[n][n] += exshift;
        d[n]     = H[n][n];
        e[n]     = 0;
        --n;
        iter = 0;
      } else if ( l == n-1 ) { // Two roots found
        w = H[n][n-1] * H[n-1][n];
        p = (H[n-1][n-1] - H[n][n]) / 2;
        q = p * p + w;
        z = TDMath.sqrt( Math.abs(q) );
        H[n][n]     += exshift;
        H[n-1][n-1] += exshift;
        x            = H[n][n];
        if ( q >= 0 ) { // Real pair
          if ( p >= 0 ) { z = p + z; } 
          else          { z = p - z; }
          d[n-1] = x + z;
          d[n]   = d[n-1];
          if ( z != 0 ) d[n] = x - w / z;
          e[n-1] = 0;
          e[n]   = 0;
          x      = H[n][n-1];
          s      = Math.abs(x) + Math.abs(z);
          p      = x / s;
          q      = z / s;
          r      = TDMath.sqrt(p * p+q * q);
          p      = p / r;
          q      = q / r;
          for ( int j = n-1; j < nn; ++j ) { // Row modification
            z         = H[n-1][j];
            H[n-1][j] = q * z       + p * H[n][j];
            H[n][j]   = q * H[n][j] - p * z;
          }
          for ( int i = 0; i <= n; ++i ) { // Column modification
            z         = H[i][n-1];
            H[i][n-1] = q * z       + p * H[i][n];
            H[i][n]   = q * H[i][n] - p * z;
          }
          for ( int i = low; i <= high; ++i ) { // Accumulate transformations
            z         = V[i][n-1];
            V[i][n-1] = q * z       + p * V[i][n];
            V[i][n]   = q * V[i][n] - p * z;
          }
        } else { // Complex pair
          d[n-1] = x + p;
          d[n]   = x + p;
          e[n-1] = z;
          e[n]   = -z;
        }
        n = n - 2;
        iter = 0;
        // No convergence yet
      } else {
        // Form shift
        x = H[n][n];
        y = 0;
        w = 0;
        if ( l < n ) {
          y = H[n-1][n-1];
          w = H[n][n-1] * H[n-1][n];
        }
        if ( iter == WITIKSON_ITER ) { // Wilkinson's original ad hoc shift
          exshift += x;
          for ( int i = low; i <= n; ++i ) H[i][i] -= x;
          s = Math.abs(H[n][n-1]) + Math.abs(H[n-1][n-2]);
          x = y = WIKINSON_1 * s;
          w = WIKINSON_2 * s * s;
        }
        if ( iter == MATLAB_ITER ) { // MATLAB's new ad hoc shift
          s = (y - x) / 2;
          s = s * s + w;
          if ( s > 0 ) {
            s = TDMath.sqrt(s);
            if ( y < x ) s = -s;
            s = x - w / ((y - x) / 2 + s);
            for ( int i = low; i <= n; ++i ) H[i][i] -= s;
            exshift += s;
            x = y = w = MATLAB;
          }
        }

        iter = iter + 1;   // (Could check iteration count here.)
        int m = n-2; // Look for two consecutive small sub-diagonal elements
        while ( m >= l ) {
          z = H[m][m];
          r = x - z;
          s = y - z;
          p = (r * s - w) / H[m+1][m] + H[m][m+1];
          q = H[m+1][m+1] - z - r - s;
          r = H[m+2][m+1];
          s = Math.abs(p) + Math.abs(q) + Math.abs(r);
          p = p / s;
          q = q / s;
          r = r / s;
          if ( m == l ) break;
          if ( Math.abs(H[m][m-1]) * (Math.abs(q) + Math.abs(r)) < EPSILON * (Math.abs(p) * (Math.abs(H[m-1][m-1]) + Math.abs(z) + Math.abs(H[m+1][m+1])))) break;
          m--;
        }
        for ( int i = m+2; i <= n; ++i ) {
          H[i][i-2] = 0;
          if ( i > m+2 ) H[i][i-3] = 0;
        }
        for ( int k = m; k <= n-1; ++k ) { // Double QR step involving rows l:n and columns m:n
          boolean notlast = ( k != n-1 );
          if ( k != m ) {
            p = H[k][k-1];
            q = H[k+1][k-1];
            r = (notlast ? H[k+2][k-1] : 0);
            x = Math.abs(p) + Math.abs(q) + Math.abs(r);
            if ( x == 0 ) continue;
            p = p / x;
            q = q / x;
            r = r / x;
          }
          s = TDMath.sqrt(p * p + q * q + r * r);
          if ( p < 0 ) s = -s;
          if ( s != 0 ) {
            if ( k != m ) {
              H[k][k-1] = -s * x;
            } else if ( l != m ) {
              H[k][k-1] = -H[k][k-1];
            }
            p = p + s;
            x = p / s;
            y = q / s;
            z = r / s;
            q = q / p;
            r = r / p;
            for ( int j = k; j < nn; ++j ) { // Row modification
              p = H[k][j] + q * H[k+1][j];
              if ( notlast ) {
                p = p + r * H[k+2][j];
                H[k+2][j] = H[k+2][j] - p * z;
              }
              H[k][j] = H[k][j] - p * x;
              H[k+1][j] = H[k+1][j] - p * y;
            }
            for ( int i = 0; i <= Math.min(n,k+3); ++i ) { // Column modification
              p = x * H[i][k] + y * H[i][k+1];
              if ( notlast ) {
                p = p + z * H[i][k+2];
                H[i][k+2] = H[i][k+2] - p * r;
              }
              H[i][k] = H[i][k] - p;
              H[i][k+1] = H[i][k+1] - p * q;
            }
            for ( int i = low; i <= high; ++i ) { // Accumulate transformations
              p = x * V[i][k] + y * V[i][k+1];
              if ( notlast ) {
                p = p + z * V[i][k+2];
                V[i][k+2] = V[i][k+2] - p * r;
              }
              V[i][k] = V[i][k] - p;
              V[i][k+1] = V[i][k+1] - p * q;
            }
          }  // (s != 0)
        }  // k loop
      }  // check convergence
    }  // while (n >= low)
    if ( norm == 0 ) return;
    for ( n = nn-1; n >= 0; --n ) { // Backsubstitute to find vectors of upper triangular form
      p = d[n];
      q = e[n];
      if ( q == 0 ) { // Real vector
        int l = n;
        H[n][n] = 1;
        for ( int i = n-1; i >= 0; --i ) {
          w = H[i][i] - p;
          r = 0;
          for ( int j = l; j <= n; ++j ) r = r + H[i][j] * H[j][n];
          if ( e[i] < 0 ) {
            z = w;
            s = r;
          } else {
            l = i;
            if ( e[i] == 0 ) {
              H[i][n] = ( w != 0 )? -r / w : -r / (EPSILON * norm);
              // if ( w != 0 ) { H[i][n] = -r / w; } else { H[i][n] = -r / (EPSILON * norm); }
            } else { // Solve real equations
              x = H[i][i+1];
              y = H[i+1][i];
              q = (d[i] - p) * (d[i] - p) + e[i] * e[i];
              t = (x * s - z * r) / q;
              H[i][n] = t;
              H[i+1][n] = (Math.abs(x) > Math.abs(z))? (-r - w * t) / x : (-s - y * t) / z;
              // if (Math.abs(x) > Math.abs(z)) { H[i+1][n] = (-r - w * t) / x; } else { H[i+1][n] = (-s - y * t) / z; }
            }
            t = Math.abs(H[i][n]); // Overflow control
            if ( (EPSILON * t) * t > 1 ) {
               for ( int j = i; j <= n; ++j ) H[j][n] = H[j][n] / t;
            }
          }
        }
      } else if (q < 0) { // Complex vector
        int l = n-1;
        if (Math.abs(H[n][n-1]) > Math.abs(H[n-1][n])) { // Last vector component imaginary so matrix is triangular
          H[n-1][n-1] = q / H[n][n-1];
          H[n-1][n]   = -(H[n][n] - p) / H[n][n-1];
        } else {
          cdiv( 0, -H[n-1][n], H[n-1][n-1]-p, q, H[n-1], n ); // H[n-1][n-1] = cdivr; // H[n-1][n]   = cdivi;
        }
        H[n][n-1] = 0;
        H[n][n]   = 1;
        for ( int i = n-2; i >= 0; --i ) {
          float ra,sa,vr,vi;
          ra = 0;
          sa = 0;
          for ( int j = l; j <= n; ++j ) {
            ra = ra + H[i][j] * H[j][n-1];
            sa = sa + H[i][j] * H[j][n];
          }
          w = H[i][i] - p;
          if ( e[i] < 0 ) {
            z = w;
            r = ra;
            s = sa;
          } else {
            l = i;
            if ( e[i] == 0 ) {
              cdiv( -ra, -sa, w, q, H[i], n ); // H[i][n-1] = cdivr; // H[i][n]   = cdivi;
            } else { // Solve complex equations
              x  = H[i][i+1];
              y  = H[i+1][i];
              vr = (d[i] - p) * (d[i] - p) + e[i] * e[i] - q * q;
              vi = (d[i] - p) * 2 * q;
              if ( vr == 0 & vi == 0 ) {
                vr = EPSILON * norm * (Math.abs(w) + Math.abs(q) +
                Math.abs(x) + Math.abs(y) + Math.abs(z));
              }
              cdiv( x*r-z*ra+q*sa, x*s-z*sa-q*ra, vr, vi, H[i], n ); // H[i][n-1] = cdivr; // H[i][n]   = cdivi;
              if (Math.abs(x) > (Math.abs(z) + Math.abs(q))) {
                H[i+1][n-1] = (-ra - w * H[i][n-1] + q * H[i][n]) / x;
                H[i+1][n]   = (-sa - w * H[i][n] - q * H[i][n-1]) / x;
              } else {
                cdiv( -r-y*H[i][n-1], -s-y*H[i][n], z, q, H[i+1], n ); // H[i+1][n-1] = cdivr; // H[i+1][n]   = cdivi;
              }
            }
            t = Math.max(Math.abs(H[i][n-1]),Math.abs(H[i][n])); // Overflow control
            if ( (EPSILON * t) * t > 1 ) {
              for ( int j = i; j <= n; ++j ) {
                H[j][n-1] = H[j][n-1] / t;
                H[j][n]   = H[j][n] / t;
              }
            }
          }
        }
      }
    }
    for ( int i = 0; i < nn; ++i ) { // Vectors of isolated roots
      if ( i < low | i > high ) {
        for ( int j = i; j < nn; ++j ) V[i][j] = H[i][j];
      }
    }
    for ( int j = nn-1; j >= low; --j ) { // Back transformation to get eigenvectors of original matrix
      for ( int i = low; i <= high; ++i ) {
        z = 0;
        for ( int k = low; k <= Math.min(j,high); ++k ) z = z + V[i][k] * H[k][j];
        V[i][j] = z;
      }
    }
  }


  /** Check for symmetry, then construct the eigenvalue decomposition Structure to access D and V.
  @param Arg    Square matrix
  */

  public Eigenvalue( float[][] A, int n )
  {
    this.n = n;
    V = new float[n][n];
    d = new float[n];
    e = new float[n];
    issymmetric = true;
    for (int j = 0; (j < n) && issymmetric; j++ ) for (int i = 0; (i < n) && issymmetric; i++ ) issymmetric = (A[i][j] == A[j][i]);
    if ( issymmetric ) {
      for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) V[i][j] = A[i][j];
      tred2(); // Tridiagonalize.
      tql2(); // Diagonalize.
    } else {
      H = new float[n][n];
      ort = new float[n];
      for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) H[i][j] = A[i][j];
      orthes(); // Reduce to Hessenberg form.
      hqr2(); // Reduce Hessenberg to real Schur form.
    }
  }

  // /** @return the eigenvector matrix
  // */
  // public JMatrix getV () { return new JMatrix(V,n,n); }

  // /** @return the real parts of the eigenvalues - real(diag(D))
  // */
  // public float[] getRealEigenvalues () { return d; }

  // /** @return the imaginary parts of the eigenvalues - imag(diag(D))
  // */
  // public float[] getImagEigenvalues () { return e; }

  // /** @return the block diagonal eigenvalue matrix - D
  // */
  // public JMatrix getD () 
  // {
  //   JMatrix X = new JMatrix(n,n);
  //   float[][] D = X.getArray();
  //   for (int i = 0; i < n; i++) {
  //     for (int j = 0; j < n; j++) D[i][j] = 0;
  //     D[i][i] = d[i];
  //     if (e[i] > 0) { D[i][i+1] = e[i]; }
  //     else if (e[i] < 0) { D[i][i-1] = e[i]; }
  //   }
  //   return X;
  // }


  public float getRealEigenvalue( int j ) { return d[j]; }

  public float getImagEigenvalue( int j ) { return d[j]; }

  /** eigenvector are stored as columns in the matrix V
   * @param i  vector component
   * @param j  eigenvector index
   * @return the i-th component of the j-th eigenvector 
   */
  public float getEigenvector( int i, int j ) { return V[i][j]; }
  
}
