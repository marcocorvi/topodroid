/* @file MyTitleBar.java
 *
 * @author marco corvi
 * @date july 2018
 *
 * @brief TopoDroid title bar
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
import android.util.AttributeSet;

import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.PopupWindow;

import android.view.View;
import android.view.Gravity;
import android.view.LayoutInflater;

import android.graphics.drawable.ColorDrawable;

public class MyTitleBar extends LinearLayout implements View.OnClickListener
{

  public interface OnTitleBarListener {
    void onTitleBarButton( int index );   // 0..3
  }

  public interface OnTitleBarMenuListener {
    void onTitleBarMenuItem( int button, int item, String text );
  }

  private int[] IDS = { R.id.title_btn0, R.id.title_btn1, R.id.title_btn2, R.id.title_btn3, R.id.title_btn4 };
  private boolean[] mEnabled = { true, true, true, true, true };

  private TextView mTitle;
  private OnTitleBarListener mListener = null;
  private OnTitleBarMenuListener mMenuListener = null;
  private String[][] mEntries = new String[ IDS.length ][];    // null = plain button
  private ListPopupWindow[] mPopup = new ListPopupWindow[ IDS.length ];


  public MyTitleBar( Context ctx, AttributeSet attrs )
  {
    super( ctx, attrs );
    setOrientation( HORIZONTAL );
    setGravity( Gravity.CENTER_VERTICAL );
    int pad = (int)( 14 * ctx.getResources().getDisplayMetrics().density + 0.5f );
    setPaddingRelative( pad, 0, pad, 0);
    if ( TDSetting.mTitleBar2 ) {
      setOrientation( VERTICAL );
      LayoutInflater.from( ctx ).inflate( R.layout.my_title_bar2, this, true );
    } else {
      LayoutInflater.from( ctx ).inflate( R.layout.my_title_bar, this, true );
    }
    mTitle = (TextView) findViewById( R.id.title_text );
    for ( int id : IDS ) findViewById( id ).setOnClickListener( this );
    if ( TDSetting.mMinimalTabs ) {
      mEnabled[3] = mEnabled[4] = false;
      findViewById( IDS[3] ).setVisibility( View.GONE );
      findViewById( IDS[4] ).setVisibility( View.GONE );
    }
  }

  /** enable/disable a button
   * @param index   button index
   * @param enabled whether to enable the button or not
   */
  public void setButtonEnabled( int index, boolean enabled )
  {
    if ( index >= 0 && index < IDS.length ) {
      mEnabled[index] = enabled;
    }
  }

  /** set the text color to gray of a button
   * @param index  button index
   */
  public void setButtonSelected( int index )
  { 
    if ( index >= 0 && index < IDS.length ) {
      setButtonColor( index, 0xffffffff ); 
    }
  }

  /** set the text color of a button
   * @param index  button index
   * @param color  button color
   */
  public void setButtonColor( int index, int color )
  {
    if ( index >= 0 && index < IDS.length ) {
      ((Button)findViewById( IDS[index] )).setTextColor( color );
    }
  }

  /** set the title textview
   * @param text    title text
   */
  public void setTitle( CharSequence text ) { mTitle.setText( text ); }

  /** set the title textview
   * @param res    title resource
   */
  public void setTitle( int res )           { mTitle.setText( res ); }

  /** set the title text color
   * @param color text color
   */
  public void setTitleColor( int color )    { mTitle.setTextColor( color ); }

  /** set the button listener
   * @param l  listener
   */
  public void setOnTitleBarListener( OnTitleBarListener l ) { mListener = l; }

  /** set the menu listener
   * @param l  listener
   */
  public void setOnTitleBarMenuListener( OnTitleBarMenuListener l ) { mMenuListener = l; }


  // public void setButtonText( int index, CharSequence text ) { ((Button) findViewById( IDS[index] )).setText( text ); }
  
  // public void setButtonText( int index, int stringRes ) { ((Button) findViewById( IDS[index] )).setText( stringRes ); }

  /** set a button visibility
   * @param index    button index
   * @param visible  whether the button is visible
   */
  public void setButtonVisible( int index, boolean visible ) { findViewById( IDS[index] ).setVisibility( visible ? VISIBLE : GONE ); }

  /** give a button a pull-down list; pass null to make it a plain button again 
   * set a button menus
   * @param index    button index
   * @param entries  menu list
   */
  public void setButtonMenu( int index, String[] entries )
  {
    mEntries[index] = entries;
    mPopup[index] = null;
  }

  /** get the number of entries for a button
   * @param button   button index
   */
  public int getEntriesCount( int button ) 
  { 
    return ( mEntries[button] == null )? 0 : mEntries[button].length;
  }
  
  /** display a button menus
   * @param int    button index
   * @param anchor button view
   */
  private void showMenu( final int button, View anchor )
  {
    final String[] entries = mEntries[button];
    if ( entries == null || entries.length == 0 ) return;
    if ( ! mEnabled[button] ) return;
    final ListPopupWindow pw = new ListPopupWindow( getContext() );
    ArrayAdapter< String > adapter = new ArrayAdapter<>( getContext(), R.layout.my_title_menu_item, entries );
    pw.setAdapter( adapter );
    pw.setAnchorView( anchor );
    pw.setModal( true );
    pw.setBackgroundDrawable( new ColorDrawable( 0xff334455 ) );
    pw.setContentWidth( ListItemAdapter.measureWidth( getContext(), adapter ) );
    pw.setOnItemClickListener( new AdapterView.OnItemClickListener() {
      @Override public void onItemClick( AdapterView<?> parent, View view, int k, long id ) {
        pw.dismiss();
        if ( mMenuListener != null ) mMenuListener.onTitleBarMenuItem( button, k, entries[k] );
      }
    } );
    pw.setOnDismissListener( new PopupWindow.OnDismissListener() {
      @Override public void onDismiss() { mPopup[ button ] = null; }
    } );
    mPopup[button] = pw;
    pw.show();
    ListView lv = pw.getListView();
    if ( lv != null ) {
      // lv.setDivider( new ColorDrawable( getResources().getColor( R.color.divider ) ) );
      // lv.setDividerHeight( getResources().getDimensionPixelSize( R.dimen.dividersmall ) );
      lv.setDivider( new ColorDrawable( 0xff6699ff ) );
      lv.setDividerHeight( 2 );
    }
  }
  
  @Override public void onClick( View v )
  {
    for ( int k = 0; k < IDS.length; ++k ) {
      if ( v.getId() == IDS[k] ) {
        if ( mEntries[k] == null || mEntries[k].length == 0 ) {
          if ( mListener != null ) mListener.onTitleBarButton( k ); // plain button
        } else {
          if ( mEntries[k].length > 1 ) {
            if ( mPopup[k] == null ) { // show pull-down menus
              showMenu( k, v );        // button owns a pull-down list
            } else {
              mPopup[k].dismiss();
              mPopup[k] = null;
            }
          } else { // mEntries[k].length == 1
            if ( mMenuListener != null ) {
              mMenuListener.onTitleBarMenuItem( k, 0, mEntries[k][0] );
            }
          }
        }
        return;
      }
    }
  }

}

