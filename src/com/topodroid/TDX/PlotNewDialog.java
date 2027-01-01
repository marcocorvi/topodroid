/* @file PlotNewDialog.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief TopoDroid new-plot dialog
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDString;
import com.topodroid.ui.MyKeyboard;
import com.topodroid.ui.MyDialog;
import com.topodroid.prefs.TDSetting;

import java.util.Locale;

import android.os.Bundle;

import android.content.Context;

import android.widget.EditText;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.LinearLayout;
import android.view.View;

class PlotNewDialog extends MyDialog
                    implements View.OnClickListener
                    , View.OnLongClickListener
{
  private INewPlot mMaker;
  // private boolean notDone;

  private EditText mEtName;
  private EditText mEtStart;
  // private EditText mEditProject;

  private Button   mBtnOK;
  private Button   mBtnBack;
  private CheckBox mCBprojected;
  private CheckBox mCBdangling;
  private RadioButton mRBplan; // FIXME_WHICH
  private RadioButton mRBprofile;
  private RadioButton mRBboth;
  private int mIndex;
  private String mStart;
  private int mAzimuth;
  private int mOblique;
  private MyKeyboard mKeyboard = null;
  private int mWhich = -1;
  private boolean mDuplicate = false;

  /** cstr
   * @param context    context
   * @param app        application
   * @param maker      ...
   * @param index      index = proposed name of plot
   * @param start      start station
   * @param azimuth    azimuth of projected profile or -1
   * @param oblique    oblique of projected profile 
   * @param duplicate  whether the plot will be a duplicate 
   * @param which      preferred plot type: 0 plan, 1 profile. 2 both-coupled (4 force plan, 5 force profile, 6 force both)
   */
  PlotNewDialog( Context context, TopoDroidApp app, INewPlot maker, int index, String start, int azimuth, int oblique, boolean duplicate, int which )
  {
    super( context, app, R.string.PlotNewDialog );
    mMaker  = maker;
    mIndex  = index;
    mStart  = start;
    mAzimuth = azimuth;
    mOblique = oblique;
    mDuplicate = duplicate;
    // notDone = true;
    mWhich = which; // ENNABEL
  }

// -------------------------------------------------------------------
  @Override
  protected void onCreate(Bundle savedInstanceState) 
  {
    super.onCreate(savedInstanceState);
    initLayout( R.layout.plot_new_dialog, R.string.plot_new );

    mEtName  = (EditText) findViewById(R.id.edit_plot_name);
    mEtStart = (EditText) findViewById(R.id.edit_plot_start);
    // mEditProject = (EditText) findViewById(R.id.plot_project);

    mEtName.setText( String.format(Locale.US, "%d", mIndex ) );

    if ( mStart == null ) {
      // if current station is set:
      String station = null;
      if ( TDSetting.mFixedOrigin ) {
        station = mApp.getFirstPlotOrigin( );
        if ( station == null ) station = mApp.getFirstStation();
      } else {
        if ( TDInstance.datamode == SurveyInfo.DATAMODE_DIVING ) {
          station = mApp.getFirstStation();
        } else {
          station = mApp.getCurrentOrLastStation();
        }
      }
      if ( station == null ) station = TDSetting.mInitStation;
      if ( station != null ) mEtStart.setText( station );
      mEtStart.setOnLongClickListener( this );
    } else { 
      mEtStart.setText ( mStart );
      mEtStart.setInputType( android.text.InputType.TYPE_NULL );
    }

    mBtnOK = (Button) findViewById(R.id.btn_ok );
    mBtnBack = (Button) findViewById(R.id.btn_cancel );
    mBtnOK.setOnClickListener( this );
    mBtnOK.setOnLongClickListener( this );

    mBtnBack.setOnClickListener( this );

    mCBprojected = (CheckBox)findViewById( R.id.button_projected );
    mCBdangling = (CheckBox)findViewById( R.id.button_dangling );
    if ( mStart == null ) {
      if ( ! TDLevel.overAdvanced ) {
        mCBprojected.setVisibility( View.GONE );
      }
      mCBdangling.setChecked( false );
      if ( ! TDLevel.overExpert ) {
        mCBdangling.setVisibility( View.GONE );
      }
    } else {
      mCBprojected.setVisibility( View.GONE );
      mCBdangling.setVisibility( View.GONE );
    }

    LinearLayout layout5 = (LinearLayout)findViewById( R.id.layout5 ); // FIXME_WHICH
    mRBplan    = (RadioButton) findViewById( R.id.which_plan );
    mRBprofile = (RadioButton) findViewById( R.id.which_profile );
    mRBboth    = (RadioButton) findViewById( R.id.which_both );
    // mRBboth.setChecked( true );
    // if ( mWhich >= 0 || ! TDLevel.overTester ) { // fall back to coupled plan-profile
    //   layout5.setVisibility( View.GONE );
    //   if ( mWhich < 0 ) mWhich = 2;
    // }
    if ( mWhich >= 4 ) {
      layout5.setVisibility( View.GONE );
      mWhich = mWhich % 4;
    } 
    if ( mWhich == 0 ) { mRBplan.setChecked( true ); }
    else if ( mWhich == 1 ) { mRBprofile.setChecked( true ); }
    else { mRBboth.setChecked( true ); }

    mKeyboard = MyKeyboard.getMyKeyboard( mContext, findViewById( R.id.keyboardview ), R.xml.my_keyboard_base_sign, R.xml.my_keyboard_qwerty );

    if ( TDSetting.mKeyboard ) {
      MyKeyboard.registerEditText( mKeyboard, mEtName,  MyKeyboard.FLAG_POINT_LCASE_2ND );
      int flag = ( TDSetting.mStationNames == 1 ) ? MyKeyboard.FLAG_POINT : MyKeyboard.FLAG_POINT_LCASE_2ND;
      MyKeyboard.registerEditText( mKeyboard, mEtStart, flag);
      // MyKeyboard.registerEditText( mKeyboard, mEditProject, 0 ); // MyKeyboard.FLAG_POINT );
    } else {
      mKeyboard.hide();
      if ( TDSetting.mStationNames == 1 ) {
        mEtStart.setInputType( TDConst.NUMBER_DECIMAL );
      }
      // mEditProject.setInputType( TDConst.NUMBER );
    }
  }

  /** implements user long-tap
   * @param v tapped view
   * @return true if the tap has been handled
   */
  @Override
  public boolean onLongClick(View v) 
  {
    if ( v.getId() == R.id.edit_plot_start ) { // mEtStart
      CutNPaste.makePopup( mContext, (EditText)v );
      return true;
    }
    return false;
  }

  /** implements user tap - FIXME synchronized ?
   * @param v tapped view
   */
  @Override
  public void onClick(View v) 
  {
    CutNPaste.dismissPopup();
    MyKeyboard.close( mKeyboard );

    // When the user clicks, just finish this activity.
    // onPause will be called, and we save our data there.
    Button b = (Button) v;

    int vid = v.getId( );
    if ( vid == R.id.btn_ok ) {
      if ( ! handleOK( ) ) return;
    // } else if ( vid == R.id.btn_cancel ) {
    //   /* nothing */
    }
    dismiss();
  }

  /** handle a press of the button "ok"
   * @return true if the tap has been handled
   */
  private boolean handleOK( )
  {
    String plot_name  = TDString.spacesToUnderscore( mEtName.getText().toString() ); // this trims the string

    String plot_start = ( mStart == null )? TDString.noSpaces( mEtStart.getText().toString() ) : mStart;
    // String view  = mEditView.getText().toString();
    // String view = null;
    if ( ! TDString.checkName( plot_name, mEtName, mContext.getResources() ) ) {
      return false;
    }

    // if ( mApp.hasSurveyPlotName( plot_name ) ) { // this checks "plot_name"
    //   mEtName.setError( resString( R.string.error_name_duplicate ) );
    //   return false;
    // }
    if ( mMaker.hasSurveyPlot( plot_name ) ) { // this checks "plot_name" + "p"
      mEtName.setError( resString( R.string.plot_duplicate_name ) );
      return false;
    }
    // if ( ! TDUtil.isStationName( plot_name ) ) {
    //   mEtName.setError( resString( R.string.bad_station_name ) );
    //   return false;
    // }

    // if ( plot_start == null ) { // CANNOT HAPPEN
    //   mEtStart.setError( resString( R.string.error_start_required ) );
    //   return false;
    // }

    int which = 2;  // FIXME_WHICH
    if ( mRBplan.isChecked() ) { which = 0; }
    else if ( mRBprofile.isChecked() ) { which = 1; }
    
    // plot_start = TDUtil.toStationFromName( plot_start );
    if ( mStart == null ) {
      if ( TDString.isNullOrEmpty( plot_start ) ) {
        mEtStart.setError( resString( R.string.error_start_required ) );
        return false;
      } 
      if ( ! TDUtil.isStationName( plot_start ) ) {
        mEtStart.setError( resString( R.string.bad_station_name ) );
        return false;
      }
      boolean dangling = TDLevel.overExpert && mCBdangling.isChecked();
      if ( ! ( dangling || mMaker.hasSurveyStation( plot_start ) ) ) {
        mEtStart.setError( resString( R.string.error_station_non_existing ) );
        return false;
      }
      boolean projected = false;
      if ( TDLevel.overAdvanced ) {
        projected = mCBprojected.isChecked();
      }
      if ( which > 0 && projected ) { // FIXME_WHICH
        mMaker.doProjectionDialog( which, plot_name, plot_start );
      } else {
        TDLog.v(" new plot " + plot_name + " start " + plot_start + " which " + which );
        mMaker.makeNewPlot( which, plot_name, plot_start, true, false, 0, 0 ); // true  extended,  false duplicate
      }
    } else {
      if ( which > 0 && mAzimuth >= 0 ) { // FIXME_WHICH
        mMaker.makeNewPlot( which, plot_name, mStart, false, mDuplicate, mAzimuth, mOblique );
      } else {
        mMaker.makeNewPlot( which, plot_name, mStart, true, mDuplicate, 0, 0 );
      }
    }

    return true;
  }

  /** handle a press on the BACK button
   */
  @SuppressWarnings("deprecated")
  @Override
  public void onBackPressed()
  {
    if ( CutNPaste.dismissPopup() ) return;
    if ( MyKeyboard.close( mKeyboard ) ) return;
    dismiss();
  }
}

