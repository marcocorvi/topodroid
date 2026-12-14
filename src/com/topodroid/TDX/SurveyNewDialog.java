/* @file SurveyNewDialog.java
 *
 * @author marco corvi
 * @date may 2012
 *
 * @brief TopoDroid survey activity
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDLock;
import com.topodroid.util.TDString;
import com.topodroid.util.TDUtil;
import com.topodroid.ui.MyDialog;
import com.topodroid.prefs.TDSetting;

import java.util.List;
import java.util.ArrayList;

// import android.app.Activity;
// import android.app.Dialog;
import android.os.Bundle;
import android.app.DatePickerDialog;

import android.content.Context;
// import android.content.Intent;

import android.widget.EditText;
// import android.widget.TextView;
import android.widget.Button;
import android.widget.CheckBox;

import android.text.InputType;

import android.view.View;
import android.view.View.OnFocusChangeListener;
// import android.view.ViewGroup.LayoutParams;
// import android.view.View.OnClickListener;
// import android.widget.AdapterView;
// import android.widget.AdapterView.OnItemClickListener;

class SurveyNewDialog extends MyDialog
                      implements View.OnClickListener
                      , View.OnLongClickListener
                      , ITeamText
{
  // private final static String EMPTY = "";

  private final MainWindow mParent;

  private EditText mEditName;
  private Button   mEditDate;
  private EditText mEditTeam;
  private EditText mEditDecl;
  private EditText mEditStation;
  private EditText mEditComment;
  // private CheckBox mCBxsections; // checkbox whether xsections are private
  private CheckBox mCBdatamode;

  private MyDateSetListener mDateListener;

  private Button mBTsave;
  private Button mBTopen;
  private Button mBTback;

  private final TopoDroidApp mApp;
  private SurveyInfo info;

  private long mOldSid = -1L;
  private long mOldId  = -1L;
  private boolean mWarnTeam;
  private String mOldSurvey;

// -------------------------------------------------------------------
  /** cstr
   * @param context  context
   * @param parent   parent activity, ie, MainWindow
   * @param old_sid  old survey ID, from which to populate the new survey
   * @param old_id   old shot ID, to start populating the new survey
   */
  SurveyNewDialog( Context context, MainWindow parent, long old_sid, long old_id, String old_survey )
  {
    super( context, null, R.string.SurveyNewDialog ); // null app
    mParent = parent;
    mApp    = (TopoDroidApp) mParent.getApplication();
    mOldSid = old_sid;
    mOldId  = old_id;
    mOldSurvey = old_survey;
    mWarnTeam = true;
  }

  @Override
  protected void onCreate( Bundle savedInstanceState) 
  {
    super.onCreate( savedInstanceState );

    initLayout( R.layout.survey_new_dialog, R.string.title_survey_new );

    mEditName    = (EditText) findViewById(R.id.survey_name);
    mEditDate    = (Button) findViewById(R.id.survey_date);
    mEditTeam    = (EditText) findViewById(R.id.survey_team);
    mEditStation = (EditText) findViewById(R.id.survey_station);
    mEditDecl    = (EditText) findViewById(R.id.survey_decl);
    mEditComment = (EditText) findViewById(R.id.survey_comment);
    // mCBxsections = (CheckBox) findViewById(R.id.survey_xsections);
    // mCBxsections.setChecked( ! TDSetting.mSharedXSections );
    mCBdatamode  = (CheckBox) findViewById(R.id.survey_datamode);
    if ( ! ( TDLevel.overExpert && TDSetting.mDivingMode ) ) mCBdatamode.setVisibility( View.GONE );

    mEditDecl.setOnFocusChangeListener( new OnFocusChangeListener() {
      @Override
      public void onFocusChange( View v, boolean has_focus ) {
        if ( ! has_focus ) {
          if ( SurveyInfo.declinationOutOfRange( mEditDecl ) ) {
            mEditDecl.setText("");
	  }
	} 
      }
    } );

    mDateListener = new MyDateSetListener( mEditDate );
    mEditDate.setOnClickListener( this );

    // mEditStation.setText( TDSetting.mInitStation );
    mEditStation.setHint( String.format( resString( R.string.start_station ), TDSetting.mInitStation ) );
    mEditStation.setOnLongClickListener( this );

    if ( TDSetting.mDefaultTeam.length() > 0 ) {
      mEditTeam.setText( TDSetting.mDefaultTeam );
    }
    if ( TDSetting.mTeamNames > 1 ) {
      mEditTeam.setInputType( InputType.TYPE_NULL );
      mEditTeam.setOnClickListener( this );
    }

    mEditDate.setText( TDUtil.currentDate() );

    mBTsave = (Button) findViewById( R.id.surveySave );
    mBTopen = (Button) findViewById( R.id.surveyOpen );
    mBTback = (Button) findViewById( R.id.surveyCancel );
    mBTsave.setOnClickListener( this );
    mBTopen.setOnClickListener( this );
    mBTback.setOnClickListener( this );
  }

  // ------------------------------------------
  @Override
  public boolean onLongClick(View v)
  {
    CutNPaste.makePopup( mContext, (EditText)v );
    return true;
  }

  public void setTeamText( String team )
  {
    if ( team != null ) {
      mEditTeam.setText( team );
    }
  }
   
  @Override
  public void onClick(View view)
  {
    CutNPaste.dismissPopup();
    if ( view instanceof EditText ) {
      ArrayList< String > names = new ArrayList< String >();
      CharSequence chars = mEditTeam.getText();
      if ( chars != null ) {
        String[] tmp = chars.toString().split(";");
        for ( String t : tmp ) {
          t.trim();
          if ( t.length() > 0 ) names.add( t );
        }
      }
      (new TeamDialog( mContext, this, names )).show();
      return;
    } else if ( view instanceof Button ) {
      Button b = (Button)view;

      if ( b == mBTback ) {
        closeDialog();
      }
      if ( b == mEditDate ) {
        String date = TDUtil.stringToDate( mEditDate.getText().toString() );
        int y = TDUtil.dateParseYear( date );
        int m = TDUtil.dateParseMonth( date );
        int d = TDUtil.dateParseDay( date );
        new DatePickerDialog( mContext, mDateListener, y, m, d ).show();
        return;
      }

      // if ( mEditName.getText() == null ) return;
      String name = TDString.spacesToUnderscore( mEditName.getText().toString() ); // this trims the string
      if ( ! TDString.checkName( name, mEditName, mContext.getResources() ) ) return; // check against null, empty, special chars
      if ( TDPath.isReservedSurveyName( name ) ) { // refuse survey with reserved name, the survey folder would be the work folder or one of its folders (a. pologea)
        mEditName.setError( resString( R.string.invalid_name ) );
        return;
      }
      if ( mApp.hasSurveyName( name ) ) {
        mEditName.setError( resString( R.string.survey_exists ) );
        return;
      }
      
      if ( ! saveSurvey( name ) ) {
        return;
      }

      // TDLog.Log( TDLog.LOG_INPUT, "SurveyDialog onClick() " + item.toString() );
      if ( b == mBTsave ) {
        // TDLog.v( "new survey save ");
        closeDialog();
        mParent.updateDisplay( );
      } else if ( b == mBTopen ) {
        // TDLog.v( "new survey open ");
        closeDialog();
        mParent.doOpenSurvey( name );
      }
      closeDialog();
    }
  }

  // ---------------------------------------------------------------

  /** save the new survey 
   * @param name   name of the new survey
   */
  private boolean saveSurvey( String name )
  {
    // if ( name == null ) return false; // guaranteed
    // name = TDString.noSpaces( name ); // already checked
    // if ( name.length() == 0 ) {
    //   mEditName.setError( resString( R.string.error_name_required ) );
    //   return false;
    // }
    // if ( mApp.hasSurveyName( name ) ) { // name already exists
    //   mEditName.setError( resString( R.string.survey_exists ) );
    //   return false;
    // }

    String date = TDUtil.stringToDate( mEditDate.getText().toString() );
    String team = mEditTeam.getText().toString();
    if ( TDString.isNullOrEmpty( team ) ) {
      if ( mWarnTeam ) {
        mEditTeam.setError( resString( R.string.error_team_required ) );
        mWarnTeam = false;
        return false;
      } else {
        team = "";
      }
    } 
    String comment = TDUtil.getTextOrEmpty( mEditComment ); // COMMENT can be empty ?
    double decl = SurveyInfo.declination( mEditDecl );
    // if ( decl >= SurveyInfo.DECLINATION_MAX ) {
    //   mEditDecl.setError( resString( R.string.error_invalid_number ) );
    //   return false;
    // }

    String init_station = TDSetting.mInitStation;
    CharSequence station_text = mEditStation.getText(); // split in pieces: 202007 crashes
    if ( station_text != null ) {
      String station = station_text.toString();
      if ( station.length() > 0 ) {
        station = TDString.noSpaces( station );
        if ( station.length() > 0 ) init_station = station;
      }
    } // if mEditStation text is empty use setting mInitStation
    if ( TDString.isNullOrEmpty( init_station ) ) init_station = TDString.ZERO;

    // date, team, comment always non-null
    // /* if ( date != null ) */ { date = date.trim(); } // else { date = ""; }
    /* if ( team != null ) */ { team = team.trim(); } // else { team = TDString.EMPTY; }
    // /* if ( comment != null ) */ { comment = comment.trim(); } // else { comment = ""; }

    int xsections = 1; // mCBxsections.isChecked() ? SurveyInfo.XSECTION_PRIVATE : SurveyInfo.XSECTION_SHARED;

    int datamode  = SurveyInfo.DATAMODE_NORMAL;
    if ( TDLevel.overExpert && TDSetting.mDivingMode && mCBdatamode.isChecked() ) datamode = SurveyInfo.DATAMODE_DIVING;

    // TDLock.waitSurveyLock( name ); // FIXME necessary ?
    long sid = mApp.setSurveyFromName( name, datamode, true, true ); // save survey name: tell app to set it into the database
    // TDLock.releaseSurveyLock( name );
	if ( sid <= 0 ) {
      TDLog.e( "Failed to set survey name in DB");
      return false;
    }
    // Note TDInstance.sid == sid
    TopoDroidApp.mData.updateSurveyInfo( TDInstance.sid, date, team, decl, comment, init_station, xsections );

    if ( mOldSid >= 0L && mOldId >= 0L ) {  // SPLIT_SURVEY
      TopoDroidApp.mData.transferShots( TDInstance.sid, mOldSid, mOldId );
      mOldSid = -1L;
      mOldId = -1L;
    }
    
    return true;
  }

  @SuppressWarnings("deprecated")
  @Override
  public void onBackPressed()
  {
    if ( CutNPaste.dismissPopup() ) return;
    closeDialog();
  }

  private void closeDialog()
  {
    if ( mOldSurvey != null ) TDLock.releaseSurveyLock( mOldSurvey );
    dismiss();
  }

}
