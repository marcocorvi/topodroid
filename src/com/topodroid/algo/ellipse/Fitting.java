/* @file Fitting.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief Ellipsoid fitting - part of this code is adapted from "MagnetoEllipsoidFitting"
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.algo.ellipse;

import com.topodroid.util.TDMath;
import com.topodroid.util.TDLog;
import com.topodroid.math.Vector3D;

import java.util.List;

public class Fitting
{
  // -------------------------------------------------------
  // orthonormalization and ellipsoid fitting are not used

  /* ORTHONORMALIZATION
  ** orthonormalize a square matrix which is almost orthonormal
   * @param R   matrix
   * @param DIM matrix size
   * @param eps ...
   * @param max ...
   *
   * the matrix is spanned by rows: M[row, col] = R[ col * DIM + row ]
   *     col 0    col 1          col DIM-1
   *     R[0*DIM] R[0*DIM+1] ... R[0*DIM+DIM-1]  row 0
   *     R{1*DIM] R{1*DIM+1] ... R[1*DIM+DIM-1]  row 1
   *     R{2*DIM] R{2*DIM+1] ... R[2*DIM+DIM-1]  row 2
   *     ...      
  static boolean orthonormalize( float[] R, int DIM, float eps, int max )
  {
    float delta = 0;
    float[] V  = new float[ DIM ];
    for (int iter = 0; iter < max; ++iter ) { 
      delta = 0;
      for (int k=0; k<DIM; ++k ) {
        int kk = k*DIM;
        for (int h=0; h<DIM; ++h ) V[h] = 0; // reset V[]
        for (int i=0; i<DIM; ++i ) { // projection of column k on the span of the others
	  if ( i == k ) continue;
          int ii = i * DIM;
	  float s = 0;
          for (int h=0; h<DIM; ++h ) s += R[kk+h] * R[ii+h]; // s = R[k,.] * R[i,.]
	  for (int h=0; h<DIM; ++h ) V[h] += s * R[ii+h];    
	  delta += abs(s);
	}
        // V[.] = Sum_i (R[k,.] * R[i,.]) R[i,.]

	for (int h=0; h<DIM; ++h ) { // remove half projection and normalize
	  R[kk+h] -= V[h] / 2;
	}
        // R[k,.] = R[k,.] - V[.]/2

        float s = 0; // normalize columns
        for (int j=0; j<DIM; ++j ) s += R[kk+j] * R[kk+j];
        s = 1.0f / sqrt(s);
        delta += abs( 1 - s );
        for (int j=0; j<DIM; ++j ) R[kk+j] *= s;
      }

      if ( delta < eps ) return true;
    }
    return false;
  }
  */

  /* iterative ELLIPSOID FITTING
  static private float applyAB( float[] A, float[] B, float x, float y, float z )
  {
    float x1 = B[0] + A[0] * x + A[1] * y + A[2] * z;
    float y1 = B[1] + A[3] * x + A[4] * y + A[5] * z;
    float z1 = B[2] + A[6] * x + A[7] * y + A[8] * z;
    return ( x1*x1 + y1*y1 + z1*z1 );
  }

  static private float errorAB( float[] A, float[] B, float[] x, float N )
  {
    float ret = 0;
    for ( int n=0; n<N; ++n ) {
      ret += abs( applyAB( A, B, x[n*3+0], x[n*3+1], x[n*3+2] ) );
    }
    return ret;
  }

  // compute the transform that takes an ellipsoid to a sphere
  //     X' = A * X + B
  // @param x   XYZ coords of N points (array of size 3*N): x[0] = X  of point 0, x[1] = Y of point 0, etc.
  // @param N   number of points
  // @param eps exit threshold
  // @param max max number of iterations
  // @param A   return A matrix
  // @param B   return B vector
  static boolean ellipsoid( float[] x, int N, float eps, int max, float[] A, float[] B )
  {
    for ( int i=0; i<3; ++i ) B[i] = 0;
    for ( int j=0; j<9; ++j ) A[j] = 0;
    A[0] = A[4] = A[8] = 1;

    float err0 = 0;
    float delta = 0.01f;
    for ( int iter = 0; iter < max; ++iter ) {
      float err;
      // normalize the A*X+B
      float s = 0;
      for ( int n=0; n<N; ++n) {
        s += applyAB( A, B, x[n*3+0], x[n*3+1], x[n*3+2] );
      }
      s = 1.0f / sqrt( s/N );
      for ( int i=0; i<3; ++i ) B[i] *= s;
      for ( int j=0; j<9; ++j ) A[j] *= s;
      err0 = errorAB( A, B, x, N );
      int change = 0;
      for ( int i=0; i<3; ++i ) {
        B[i] += delta;
        err = errorAB( A, B, x, N );
        if ( err > err0 ) {
          B[i] -= 2*delta;
          err = errorAB( A, B, x, N );
          if ( err > err0 ) {
            B[i] += delta;
          } else {
            err0 = err;
            ++ change;
          }
        } else {
          err0 = err;
          ++ change;
        }
      }
      for ( int i=0; i<9; ++i ) {
        A[i] += delta;
        err = errorAB( A, B, x, N );
        if ( err > err0 ) {
          A[i] -= 2*delta;
          err = errorAB( A, B, x, N );
          if ( err > err0 ) {
            A[i] += delta;
          } else {
            err0 = err;
            ++ change;
          }
        } else {
          err0 = err;
          ++ change;
        }
      }
      if ( change < 3 ) delta /= 2;
      if ( err0 < eps ) return true;
    }
    return false; // failed
  } */

  // adapted from MagnetoEllipsoidFitting ------------------------------------------------------

  /** (original note) This code fits data points to a 3D ellipsoid.
   * The part of the code up to the derivation of v[0] through v[9] for the 3D ellipsoid model comes from the port of MATLAB code
   * provided by Lecturer Qingde Li Department of Computer Science, University of Hull, Hull HU6 7RX, UK [q.li@hull.ac.uk]
   * Reference: * "Least Squares Ellipsoid Specific Fitting" by * Qingde Li and John G. Griffiths,
   * Proceedings of the Geometric Modeling and Processing 2004, IEEE Computer Society.
   *
   * The second part of this code that derives the length of the three axes from the ellipsoid equation is based on equations found in the article 
   * "Compound Extraction and Fitting Method for Detecting Cardiac Ventricle in SPECT Data" by Timothy S. Newman and Hong Yi,
   * 15th International Conference on Pattern Recognition, Vol. 4, 2000, pp. 328-331.
   */
  static float[]   axis = new float[3];
  static float[]   eigenvalue  = new float[3];    // matG1.getColumnDimension()];
  static float[][] eigenvector = new float[3][3]; // matG1.getRowDimension()][matCA.getColumnDimension()];

  static public void computeFit( List< Vector3D > kPoints )
  {
    float[][] S11 = new float[6][6];
    float[][] S12 = new float[6][4];
    float[][] S22 = new float[4][4];
    float[][] C   = new float[6][6];
    int i;
    C[0][0] = -1;  C[0][1] =  1;  C[0][2] =  1;
    C[1][0] =  1;  C[1][1] = -1;  C[1][2] =  1;
    C[2][0] =  1;  C[2][1] =  1;  C[2][2] = -1;
    C[3][3] = -4;
    C[4][4] = -4;
    C[5][5] = -4;
    for (i = 0; i < kPoints.size(); i++) {
      Vector3D kPoint = kPoints.get(i);
      float fX = (float)kPoint.x; 
      float fY = (float)kPoint.y; 
      float fZ = (float)kPoint.z;
      float fX2 = fX * fX; float fXY = fX * fY; float fXZ = fX * fZ;
                           float fY2 = fY * fY; float fYZ = fY * fZ;
                                                float fZ2 = fZ * fZ;
      float fX3  = fX * fX2; float fXY2 = fX * fY2; float fXZ2 = fX * fZ2;
                             float fX2Y = fX * fXY; float fX2Z = fX * fXZ; 
      float fY3  = fY * fY2;                        float fYZ2 = fY * fZ2;
                             float fY2Z = fY * fYZ;
      float fZ3  = fZ * fZ2;
      float fXYZ = fX * fY * fZ;
      float fX4   = fX * fX3; float fX2Y2 = fX * fXY2; float fX2Z2 = fX * fXZ2;
                              float fX3Y  = fX * fX2Y; float fX3Z  = fX * fX2Z;
      float fX2YZ = fX * fXYZ;
      float fY4   = fY * fY3;                          float fY2Z2 = fY * fYZ2;
      float fXY3  = fX * fY3; float fXY2Z = fX * fY2Z;
      float fY3Z  = fY * fY2Z;
      float fZ4   = fZ * fZ3;
      float fXYZ2 = fX * fYZ2;
      float fXZ3  = fX * fZ3;
      float fYZ3  = fY * fZ3;

      S11[0][0] += fX4; S11[0][1] += fX2Y2; S11[0][2] += fX2Z2; S11[0][3] += fX2YZ; S11[0][4] += fX3Z;  S11[0][5] += fX3Y;
                        S11[1][1] += fY4;   S11[1][2] += fY2Z2; S11[1][3] += fY3Z;  S11[1][4] += fXY2Z; S11[1][5] += fXY3;
                                            S11[2][2] += fZ4;   S11[2][3] += fYZ3;  S11[2][4] += fXZ3;  S11[2][5] += fXYZ2;
      // S11[0][3] += 2*fX2YZ; // S11[0][4] += 2*fX3Z;  // S11[0][5] += 2*fX3Y;
      // S11[1][3] += 2*fY3Z;  // S11[1][4] += 2*fXY2Z; // S11[1][5] += 2*fXY3;
      // S11[2][3] += 2*fYZ3;  // S11[2][4] += 2*fXZ3;  // S11[2][5] += 2*fXYZ2;
      // S11[3][3] += 4*fY2Z2; // S11[3][4] += 4*fXYZ2; // S11[3][5] += 4*fXY2Z;
      // S11[4][4] += 4*fX2Z2; // S11[4][5] += 4*fX2YZ;
      // S11[5][5] += 4*fX2Y2;

      S12[0][0] += fX3; S12[0][1]  += fX2Y; S12[0][2] += fX2Z; S12[0][3] += fX2;
      S12[1][0] += fXY2; S12[1][1] += fY3;  S12[1][2] += fY2Z; S12[1][3] += fY2;
      S12[2][0] += fXZ2; S12[2][1] += fYZ2; S12[2][2] += fZ3;  S12[2][3] += fZ2;
      S12[3][0] += fXYZ;                                       S12[3][3] += fYZ;
                                                               S12[4][3] += fXZ;
                                                               S12[5][3] += fXY;
      // S12[0][0] += 2*fX3;  // S12[0][1] += 2*fX2Y; // s12[0][2] += 2*fX2Z;
      // S12[1][0] += 2*fXY2; // S12[1][1] += 2*fY3;  // S12[1][2] += 2*fY2Z;
      // S12[2][0] += 2*fXZ2;  // S12[2][1] += 2*fYZ2; // S12[2][2] += 2*fZ3;
      // S12[3][0] += 4*fXYZ; // S12[3][1] += 4*fY2Z; // S12[3][2] += 4*fYZ2; // S12[3][3] += 2*fYZ;
      // S12[4][0] += 4*fX2Z; // S12[4][1] += 4*fXYZ; // S12[4][2] += 4*fXZ2; // S12[4][3] += 2*fXZ;
      // S12[5][0] += 4*fX2Y; // S12[5][1] += 4*fXY2; // S12[5][2] += 4*fXYZ; // S12[5][3] += 2*fXY;
 
      S22[0][3] += fX;
      S22[1][3] += fY;
      S22[2][3] += fZ;
      // S22[0][0] += 4.0*fX2; // S22[0][1] += 4.0*fXY; // S22[0][2] += 4.0*fXZ; // S22[0][3] += 2*fX;
                               // S22[1][1] += 4.0*fY2; // S22[1][2] += 4.0*fYZ; // S22[1][3] += 2*fY;
                                                        // S22[2][2] += 4.0*fZ2; // S22[2][3] += 2*fZ;
                                                                                 // S22[3][3] += 1;
 
   }
                                                                        S11[0][3] *= 2;             S11[0][4] *= 2;             S11[0][5] *= 2;
   S11[1][0] = S11[0][1];                                               S11[1][3] *= 2;             S11[1][4] *= 2;             S11[1][5] *= 2;
   S11[2][0] = S11[0][2]; S11[2][1] = S11[1][2];                        S11[2][3] *= 2;             S11[2][4] *= 2;             S11[2][5] *= 2;  
   S11[3][0] = S11[0][3]; S11[3][1] = S11[1][3]; S11[3][2] = S11[2][3]; S11[3][3]  = 4 * S11[1][2]; S11[3][4]  = 2 * S11[2][5]; S11[3][5]  = 2 * S11[1][4];
   S11[4][0] = S11[0][4]; S11[4][1] = S11[1][4]; S11[4][2] = S11[2][4]; S11[4][3]  = S11[3][4];     S11[4][4]  = 4 * S11[0][2]; S11[4][5]  = 2 * S11[0][3];
   S11[5][0] = S11[0][5]; S11[5][1] = S11[1][5]; S11[5][2] = S11[2][5]; S11[5][3]  = S11[3][5];     S11[5][4]  = S11[4][5];     S11[5][5]  = 4 * S11[0][1];

   S12[0][0] *= 2;             S12[0][1] *= 2;             S12[0][2] *= 2;
   S12[1][0] *= 2;             S12[1][1] *= 2;             S12[1][2] *= 2;
   S12[2][0] *= 2;             S12[2][1] *= 2;             S12[2][2] *= 2;
   S12[3][0] *= 4;             S12[3][1]  = 2 * S12[1][2]; S12[3][2]  = 2 * S12[2][1]; S12[3][3] *= 2;
   S12[4][0]  = 2 * S12[0][2]; S12[4][1]  = S12[3][0];     S12[4][2]  = 2 * S12[2][0]; S12[4][3] *= 2;
   S12[5][0]  = 2 * S12[0][1]; S12[5][1]  = 2 * S12[1][0]; S12[5][2]  = S12[3][0];     S12[5][3] *= 2;
 
   S22[0][0] = 4 * S12[0][3]; S22[0][1] = 2 * S12[5][3]; S22[0][2] = 2 * S12[4][3]; S22[0][3] *= 2;
   S22[1][0] = S22[0][1];     S22[1][1] = 4 * S12[1][3]; S22[1][2] = 2 * S12[3][3]; S22[1][3] *= 2;
   S22[2][0] = S22[0][2];     S22[2][1] = S22[1][2];     S22[2][2] = 4 * S12[2][3]; S22[2][3] *= 2;
   S22[3][0] = S22[0][3];     S22[3][1] = S22[1][3];     S22[3][2] = S22[2][3];     S22[3][3]  = kPoints.size();

   JMatrix matD4x4    = new JMatrix(S22); // matD4x4 is 4x4 symmetric
   JMatrix matD4x4inv = new JMatrix( 4, 4 );
   matD4x4.inverse( matD4x4inv ); // Generate inv(S22)
 
   JMatrix matE = new JMatrix(S12); // matE is 6x4
   JMatrix matD4x6 = matD4x4inv.times(matE.transpose()); // Generate inv(S22)*S12' : 4x6
   matE = matE.times(matD4x6); // Generate S12*inv(S22)*S12' : 6x6 this is symmetric
 
   JMatrix matA = new JMatrix(S11); // matA is 6x6 symmetric
   matA = matA.minus(matE); // Generate A = S11 - S12*inv(S22)*S12' : this is 6x6 symmetric
 
   JMatrix matC = new JMatrix(C); // matC is 6x6 symmetric
   JMatrix matCinv = new JMatrix( 6, 6 );
   matC.inverse( matCinv );
   JMatrix matCA = matCinv.times( matA ); // Generate CA = inv(C)*A; this is 6x6 but not symmetric

   float[] eigenval6    = new float[6];    // matCA.getColumnDimension()];
   float[][] eigenvec6 = new float[6][6]; // matCA.getRowDimension()][matCA.getColumnDimension()];
   // In EigenvalueDecomposition the columns represent the eigenvectors
   decompose( matCA.getArray(), eigenvec6, eigenval6 );
 
   // Arrange the eigenvalues and corresponding eigenvectors in descending order so that e0 >= e1 >= e2
   // Only the largest eigenvalue should be positive
   for ( int m = 0; m < 6; ++m ) {
     int index = m;
     for ( int n = m + 1; n < 6; ++n ) if ( eigenval6[n] > eigenval6[index] ) index = n;
     if ( index != m ) {
       swap( eigenval6, m, index );
       swapCols( eigenvec6, m, index );
     } // if (index != m)
   } // for (m = 0; m < 6; m++)

   // Place the eigenvector corresponding to the positive eigenvalue in v1
   float[][] v1 = new float[6][1];
 
   for (i = 0; i < 6; i++) {
     v1[i][0] = eigenvec6[i][0];
     TDLog.v("Eigenvalue[" + (i + 1) + "] = " + eigenval6[i] );
   }
 
   JMatrix matV6x1 = new JMatrix(v1);    // matrix 6x1
   JMatrix matV4x1 = matD4x6.times(matV6x1);
 
   // V2 = -inv(S22)*S12'*v1
   matV4x1 = matV4x1.times( -1 );
   float[][] v2 = matV4x1.getArray();
   float[] v = new float[10];
   for (i = 0; i < 6; i++)  v[i] = v1[i][0];
   for (i = 0; i < 4; i++)  v[i + 6] = v2[i][0];
 
   // The ellipsoid equation is
   // v[0]*x**2 + v[1]*y**2 + v[2]*z**2 + 2*v[3]*y*z + 2*v[4]*x*z + 2*v[5]*x*y + 2*v[6]*x + 2*v[7]*y + 2*v[8]*z + v[9] = 0
   // Now put in the form of the equation:
   // a[0]*x**2 + a[1]*y**2 + a[2]*z**2 + a[3]*x*y + a[4]*x*z + a[5]*y*z + a[6]*x + a[7]*y + a[8]*z = 1
   float[] a = new float[9];
   a[0] = -v[0] / v[9];
   a[1] = -v[1] / v[9];
   a[2] = -v[2] / v[9];
   a[3] = -2 * v[5] / v[9];
   a[4] = -2 * v[4] / v[9];
   a[5] = -2 * v[3] / v[9];
   a[6] = -2 * v[6] / v[9];
   a[7] = -2 * v[7] / v[9];
   a[8] = -2 * v[8] / v[9];
   // -2a[0]x0 - a[3]y0 - a[4]z0 = a[6]
   // -a[3]x0 - 2a[1]y0 - a[5]z0 = a[7]
   // -a[4]x0 - a[5]y0 - 2a[2]z0 = a[8]
   float[][] denom = new float[3][3];
   denom[0][0] = -2 * a[0]; denom[0][1] = -a[3];     denom[0][2] = -a[4];
   denom[1][0] = -a[3];     denom[1][1] = -2 * a[1]; denom[1][2] = -a[5];
   denom[2][0] = -a[4];     denom[2][1] = -a[5];     denom[2][2] = -2 * a[2];
   JMatrix matDenom = new JMatrix(denom);
   float denomDet = matDenom.det();
   float[][] num1 = new float[3][3];
   num1[0][0] = a[6]; num1[0][1] = -a[3];     num1[0][2] = -a[4];
   num1[1][0] = a[7]; num1[1][1] = -2 * a[1]; num1[1][2] = -a[5];
   num1[2][0] = a[8]; num1[2][1] = -a[5];     num1[2][2] = -2 * a[2];
   JMatrix matNum = new JMatrix(num1);
   float num1Det = matNum.det();
   float x0 = num1Det / denomDet;
   float[][] num2 = new float[3][3];
   num2[0][0] = -2 * a[0]; num2[0][1] = a[6]; num2[0][2] = -a[4];
   num2[1][0] = -a[3];     num2[1][1] = a[7]; num2[1][2] = -a[5];
   num2[2][0] = -a[4];     num2[2][1] = a[8]; num2[2][2] = -2 * a[2];
   matNum = new JMatrix(num2);

   float num2Det = matNum.det();
   float y0 = num2Det / denomDet;
   float[][] num3 = new float[3][3];
   num3[0][0] = -2 * a[0]; num3[0][1] = -a[3];     num3[0][2] = a[6];
   num3[1][0] = -a[3];     num3[1][1] = -2 * a[1]; num3[1][2] = a[7];
   num3[2][0] = -a[4];     num3[2][1] = -a[5];     num3[2][2] = a[8];
   matNum = new JMatrix(num3);
 
   float num3Det = matNum.det();
   float z0 = num3Det / denomDet;
   float e = (a[0] * x0 * x0) + (a[1] * y0 * y0) + (a[2] * z0 * z0);
   float dp = 1 / (1 + (a[3] * x0 * y0) + (a[4] * x0 * z0) + (a[5] * y0 * z0) + e);
   float[][] G1 = new float[3][3];
   G1[0][0] = a[0] * dp; G1[0][1] = 0.5f * a[3] * dp; G1[0][2] = 0.5f * a[4] * dp;
   G1[1][0] = G1[0][1];  G1[1][1] = a[1] * dp;        G1[1][2] = 0.5f * a[5] * dp;
   G1[2][0] = G1[0][2];  G1[2][1] = G1[1][2];         G1[2][2] = a[2] * dp;
   JMatrix matG1 = new JMatrix(G1);

   // In eigenvalue decomposition the columns represent the eigenvectors
   decompose( matCA.getArray(), eigenvector, eigenvalue);
 
   // Arrange the eigenvalues and corresponding eigenvectors
   // in descending order so that e0 >= e1 >= e2
   for (int m = 0; m < 3; m++) {
     int index = m;
     for ( int n = m + 1; n < 3; n++) if (eigenvalue[n] > eigenvalue[index]) index = n;
     if (index != m) {
       swap( eigenvalue, m, index );
       swapCols( eigenvector, m, index );
      } // if (index != m)
    } // for (m = 0; m < 3; m++)

    // The eigenvalues of G1 are 1/a**2, 1/b**2, and 1/c**2, where a, b, and c are the half-lengths of the principal axes.
    axis[0] = 2 / TDMath.sqrt( eigenvalue[2] );
    axis[1] = 2 / TDMath.sqrt( eigenvalue[1] );
    axis[2] = 2 / TDMath.sqrt( eigenvalue[0] );

    // The eigenvector
  }

  /** 
   * @param eigenvec   eigenvectors are stored as columns of a matrix
   * @param eigenval   eigenvalues (real)
   */
  static private void decompose( float[][] mat, float[][] eigenvec, float[] eigenval )
  {
    int n = mat[0].length;
    Eigenvalue ev = new Eigenvalue( mat, n );
    for ( int i=0; i<n; ++i ) {
      eigenval[i] = ev.getRealEigenvalue( i );
      float e = ev.getImagEigenvalue( i ); // imaginary part
      for ( int j=0; j<n; ++j ) eigenvec[j][i] = ev.getEigenvector( j, i ); // eigenvector "i", componenet "j"
    }
  }

  /** swap values in an array
   * @param vec array
   * @param i   first index
   * @param j   second index
   */
  static private void swap( float[] vec, int i, int j )
  {
    float temp = vec[i]; 
    vec[i] = vec[j];
    vec[j] = temp;
  }

  /** swap column values in a matrix
   * @param mat matrix
   * @param i   first column index
   * @param j   second column index
   */
  private static void swapCols( float[][] mat, int i, int j )
  {
    int nr = mat.length;
    for ( int n = 0; n < nr; ++n ) {
      float temp = mat[n][i];
      mat[n][i] = mat[n][j];
      mat[n][j] = temp;
    }
  }

}
