
/* stripped down Matrix class from Jama
  @author The MathWorks, Inc. and the National Institute of Standards and Technology.
  @version 5 August 1998
*/
package com.topodroid.algo.ellipse;

// import com.topodroid.util.TDMath;

public class JMatrix 
{
   private float[][] A; // vallues
   private int m; // rows
   private int n; // cols

   public JMatrix (int m, int n) 
   {
      this.m = m;
      this.n = n;
      A = new float[m][n];
   }

   // public JMatrix (int m, int n, float s) 
   // {
   //    this.m = m;
   //    this.n = n;
   //    A = new float[m][n];
   //    for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) A[i][j] = s;
   // }

   /** Construct a matrix from a 2-D array.
   @param A    Two-dimensional array of floats.
   @exception  IllegalArgumentException All rows must have the same length
   */
   public JMatrix ( float[][] A ) 
   {
     m = A.length;
     n = A[0].length;
     for (int i = 0; i < m; i++) {
       if (A[i].length != n) {
         throw new IllegalArgumentException("All rows must have the same length.");
       }
     }
     this.A = A;
   }

   // /** Construct a matrix quickly without checking arguments.
   // @param A    Two-dimensional array of floats.
   // @param m    Number of rows.
   // @param n    Number of colums.
   // */
   // public JMatrix ( float[][] A, int m, int n) 
   // {
   //    this.A = A;
   //    this.m = m;
   //    this.n = n;
   // }

   // /** Construct a matrix from a one-dimensional packed array
   // @param vals One-dimensional array of floats, packed by columns (ala Fortran).
   // @param m    Number of rows.
   // @exception  IllegalArgumentException Array length must be a multiple of m.
   // */
   // public JMatrix ( float vals[], int m) {
   //    this.m = m;
   //    n = (m != 0 ? vals.length/m : 0);
   //    if (m*n != vals.length) {
   //       throw new IllegalArgumentException("Array length must be a multiple of m.");
   //    }
   //    A = new float[m][n];
   //    for (int i = 0; i < m; i++) {
   //       for (int j = 0; j < n; j++) {
   //          A[i][j] = vals[i+j*m];
   //       }
   //    }
   // }

   /** @return a copy of this matrix
    */
   public JMatrix copy() 
   {
     JMatrix B = new JMatrix( m, n );
     for ( int i=0; i<m; ++i ) for ( int j=0; j<n; ++j ) B.A[i][j] = A[i][j];
     return B;
   }

   /** @return     Pointer to the two-dimensional array of matrix elements.
   */
   public float[][] getArray () { return A; }

   /** @return     m, the number of rows.
   */
   public int getRowDimension () { return m; }

   /** @return     n, the number of columns.
   */
   public int getColumnDimension () { return n; }

   // /** Get a single element.
   // @param i    Row index.
   // @param j    Column index.
   // @return     A(i,j)
   // @exception  ArrayIndexOutOfBoundsException
   // */
   // public float get (int i, int j) { return A[i][j]; }

   // /** Set a single element.
   // @param i    Row index.
   // @param j    Column index.
   // @param s    A(i,j).
   // @exception  ArrayIndexOutOfBoundsException
   // */
   // public void set (int i, int j, float s) { A[i][j] = s; }


   /** @return Matrix transpose.
   */
   public JMatrix transpose () 
   {
      JMatrix X = new JMatrix(n,m);
      float[][] C = X.getArray();
      for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) C[j][i] = A[i][j];
      return X;
   }

   // /** @return    maximum column sum (one-norm)
   // */
   // public float norm1 () 
   // {
   //   float f = 0;
   //   for (int j = 0; j < n; j++) {
   //      float s = 0;
   //      for (int i = 0; i < m; i++) s += TDMath.abs(A[i][j]);
   //      if ( s > f ) f = s;
   //   }
   //   return f;
   // }

   // /** @return    maximum singular value (two-norm)
   // */
   // public float norm2 () { return (new SingularValueDecomposition(this).norm2()); }

   // /** @return    maximum row sum (infinite-norm)
   // */
   // public float normInf () {
   //    float f = 0;
   //    for (int i = 0; i < m; i++) {
   //       float s = 0;
   //       for (int j = 0; j < n; j++) s += TDMath.abs(A[i][j]);
   //       if ( s > f ) f = s;
   //    }
   //    return f;
   // }

   // /** @return    sqrt of sum of squares of all elements. (frobenius-norm)
   // */
   // public float normF () {
   //   float f = 0;
   //   for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) f = TDMath.hypot(f,A[i][j]);
   //   return f;
   // }

   // /** @return C = A + B
   // @param B    another matrix
   // */
   // public JMatrix plus ( JMatrix B) 
   // {
   //   checkMatrixDimensions(B);
   //   JMatrix X = new JMatrix(m,n);
   //   float[][] C = X.getArray();
   //   for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) C[i][j] = A[i][j] + B.A[i][j];
   //   return X;
   // }

   // /** @return A = A + B
   // @param B    another matrix
   // */
   // public JMatrix plusEquals ( JMatrix B) 
   // {
   //    checkMatrixDimensions(B);
   //    for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) A[i][j] = A[i][j] + B.A[i][j];
   //    return this;
   // }

   /** @return C = A - B
   @param B    another matrix
   */
   public JMatrix minus ( JMatrix B ) 
   {
      checkMatrixDimensions(B);
      JMatrix X = new JMatrix(m,n);
      float[][] C = X.getArray();
      for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) C[i][j] = A[i][j] - B.A[i][j];
      return X;
   }

   // /** @return A = A - B
   // @param B    another matrix
   // */
   // public JMatrix minusEquals ( JMatrix B) 
   // {
   //    checkMatrixDimensions(B);
   //    for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) A[i][j] = A[i][j] - B.A[i][j];
   //    return this;
   // }

   /** @return s*A: Multiply a matrix by a scalar, C = s*A
   * @param s    scalar
   */
   public JMatrix times( float s ) 
   {
      JMatrix X = new JMatrix(m,n);
      float[][] C = X.getArray();
      for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) C[i][j] = s*A[i][j];
      return X;
   }

   // /** @return A = s*A Multiply a matrix by a scalar in place, A = s*A
   // @param s    scalar
   // */
   // public JMatrix timesEquals (float s) 
   // {
   //    for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) A[i][j] = s*A[i][j];
   //    return this;
   // }

   /** @return A * B (matrix product) 
   @param B    another matrix
   @exception  IllegalArgumentException Matrix inner dimensions must agree.
   */
   public JMatrix times ( JMatrix B )  
   {
      if (B.m != n) throw new IllegalArgumentException("Matrix inner dimensions must agree.");
      JMatrix X = new JMatrix(m,B.n);
      float[][] C = X.getArray();
      float[] Bcolj = new float[n];
      for (int i = 0; i < m; i++) for (int j = 0; j < B.n; j++) {
        float s = 0;
        for (int k = 0; k < n; k++) s += A[i][k] * B.A[k][j];
        C[i][j] = s;
      }
      return X;
   }

   // /** @return Eigenvalue Decomposition
   // @see EigenvalueDecomposition
   // */
   // public EigenvalueDecomposition eig () { return new EigenvalueDecomposition(this); }

   /** Matrix inverse - this is not from Jama
    * @return   determinant of the matrix
    * @param mat   output inverse matrix (or null)
    */
   public float inverse( JMatrix mat ) // { return solve(identity(m,m)); }
   {
     if ( m != n ) throw new IllegalArgumentException("Matrix not square");
     if ( mat != null && ( mat.m != m || mat.n != n ) ) throw new IllegalArgumentException("Matrix not square");
     int nr  = m;
     int nc  = n;
     int nc2 = 2 * nc;
     float[][] a = new float[nr][nc2];
     for ( int i = 0; i < nr; ++i) {
       for ( int j=0; j<nc; ++j ) a[i][j] = A[i][j];
       for ( int j=nc; j<nc2; ++j ) a[i][j] = ( i == (j-nc) )? 1 : 0;
     }
     float  det_val = 1;                /* determinant value */
     for (int i = 0; i < nr; ++i ) {
       // pick max in col i
       int max = i;
       for ( int i1 = i+1; i1< nr; ++i1 ) {
         if ( Math.abs( a[max][i] ) < Math.abs( a[i1][i] ) ) max = i1;
       }
       if ( max != i ) {
         for ( int j=0; j<nc2; ++j ) { // swap rows i - max
           float[] t = a[i];
           a[i] = a[max];
           a[max] = t;
         }
       }
       float pivot = a[i][i];
       if ( Math.abs( pivot ) < 1.e-7 ) return 0;
       det_val *= a[i][i];
       for ( int j=0; j<nc2; ++j ) a[i][j] /= pivot;
       for ( int ii = 0; ii < nr; ++ii ) {
         if ( ii == i ) continue;
         float alpha = a[ii][i]; //  / a[i][i];
         for ( int j=0; j<nc2; ++j ) {
           a[ii][j] -= alpha * a[i][j];
         }
       }
     }
     if ( mat != null ) {
       for ( int i = 0; i < nr; ++i) {
         for ( int j=0; j<nc; ++j ) mat.A[i][j] = a[i][nc+j];
       }
     }
     return det_val;
   }

   
   /** @return Matrix determinant
   */
   public float det () { return inverse( null ); }

   // /** Matrix rank
   // @return     effective numerical rank, obtained from SVD.
   // */
   // public int rank () { return new SingularValueDecomposition(this).rank(); }

   // /** Matrix condition (2 norm)
   // @return     ratio of largest to smallest singular value.
   // */
   // public float cond () { return new SingularValueDecomposition(this).cond(); }

   // /** Matrix trace.
   // @return     sum of the diagonal elements.
   // */
   // public float trace () 
   // {
   //    float t = 0;
   //    for (int i = 0; i < Math.min(m,n); i++) t += A[i][i];
   //    return t;
   // }


/* ------------------------
   Private Methods
 * ------------------------ */

   /** Check if size(A) == size(B) **/
   private void checkMatrixDimensions ( JMatrix B) {
      if (B.m != m || B.n != n) {
         throw new IllegalArgumentException("Matrix dimensions must agree.");
      }
   }
}
