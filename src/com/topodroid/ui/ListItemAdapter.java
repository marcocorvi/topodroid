/* @file ListItemAdapter.java
 *
 * @author marco corvi
 * @date nov 2014
 *
 * @brief TopoDroid adapter for calibration data
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.ui;

import com.topodroid.util.TDLog;
import com.topodroid.prefs.TDSetting;
import com.topodroid.TDX.R;

import android.content.Context;

import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.ListAdapter;
import android.widget.FrameLayout;

import android.view.View;
import android.view.ViewGroup;
import android.view.LayoutInflater;

// import java.util.ArrayList;

public class ListItemAdapter extends ArrayAdapter< String >
{
  private final Context context;            // context


  public ListItemAdapter( Context ctx, int id )
  {
    super( ctx, id );
    this.context = ctx;
  }


  public String get( int pos ) { return getItem(pos); }
 
  @Override
  public View getView( int pos, View convertView, ViewGroup parent )
  {
    View v = convertView;
    if ( v == null ) {
      LayoutInflater li = (LayoutInflater)context.getSystemService( Context.LAYOUT_INFLATER_SERVICE );
      try {
        v = li.inflate( R.layout.row, parent, false ); // NullPointerException
      } catch ( NullPointerException e ) {
        TDLog.e("ListItem adapter inflate view: null pointer");
	return null;
      }
    }

    String b = getItem( pos );
    if ( b != null ) {
      TextView tw = (TextView) v.findViewById( R.id.row_text );
      tw.setText( b );
      tw.setTextSize( TDSetting.mTextSize );
    }
    return v;
  }

  /** @return the width necessary to hold the entries of an adapter
   * @param ctx     context
   * @param adapter string adapter
   */
  static public int measureWidth( Context ctx, ListAdapter adapter ) 
  {
    int w = 0;
    View v = null;
    FrameLayout parent = new FrameLayout( ctx );
    int spec = View.MeasureSpec.makeMeasureSpec( 0, View.MeasureSpec.UNSPECIFIED );
    for ( int k=0; k < adapter.getCount(); ++k ) {
      v = adapter.getView( k, v, parent );
      v.measure( spec, spec );
      w = Math.max( w, v.getMeasuredWidth() );
    }
    return w;
  }
}

