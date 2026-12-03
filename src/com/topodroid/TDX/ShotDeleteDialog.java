/* @file ShotDeleteDialog.java
 *
 * @author marco corvi
 * @date may 2012
 *
 * @brief TopoDroid photo dialog (to enter the name of the photo)
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

// import com.topodroid.util.TDLog;
import com.topodroid.types.TDStatus;
import com.topodroid.ui.MyDialog;


// import android.app.Dialog;
import android.os.Bundle;

// import android.content.Intent;
import android.content.Context;

import android.widget.TextView;
import android.widget.Button;
import android.widget.CheckBox;

import android.view.View;
// import android.view.ViewGroup.LayoutParams;
// import android.view.View.OnKeyListener;
// import android.view.KeyEvent;


class ShotDeleteDialog extends MyDialog
                              implements View.OnClickListener
{
  private final ShotWindow mParent;
  private DBlock mBlk;

  // private TextView mTVstations;
  // private TextView mTVdata;
  private Button   mButtonDelete;
  // private CheckBox mCBleg; // 20261202
  private Button   mButtonCancel;

  /**
   * @param context   context
   * @param parent    parent
   * @param blk       shot block
   */
  ShotDeleteDialog( Context context, ShotWindow parent, DBlock blk )
  {
    super( context, null, R.string.ShotDeleteDialog ); // null app
    mParent  = parent;
    mBlk = blk;
    // TDLog.Log( TDLog.LOG_PHOTO, "PhotoSensorDialog");
  }

// -------------------------------------------------------------------
  @Override
  protected void onCreate(Bundle savedInstanceState) 
  {
    super.onCreate(savedInstanceState);
    // TDLog.Log(  TDLog.LOG_PHOTO, "ShotDeleteDialog onCreate" );
    initLayout( R.layout.shot_delete_dialog, R.string.title_shot_delete );
    // getWindow().setLayout( LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT );

    mButtonDelete = (Button) findViewById(R.id.shot_delete );
    mButtonCancel = (Button) findViewById(R.id.button_cancel );

    // mCBleg = (CheckBox) findViewById( R.id.leg ); // 20261202
    // mCBleg.setChecked( false );

    TextView mTVstations = (TextView) findViewById( R.id.shot_shot_stations );
    TextView mTVdata = (TextView) findViewById( R.id.shot_shot_data );
    mTVstations.setText( mBlk.Name() );
    if ( TDInstance.datamode == SurveyInfo.DATAMODE_NORMAL ) {
      mTVdata.setText( mBlk.dataStringNormal( resString(R.string.shot_data) ) );
    } else { // TDInstance.datamode == SurveyInfo.DATAMODE_NORMAL
      mTVdata.setText( mBlk.dataStringDiving( resString(R.string.shot_data) ) );
    }

    mButtonDelete.setOnClickListener( this );
    mButtonCancel.setOnClickListener( this );

    // if ( ! mBlk.isLeg() ) mCBleg.setVisibility( View.GONE ); // 20261202

  }

  @Override
  public void onClick(View v) 
  {
    Button b = (Button) v;
    if ( b == mButtonDelete ) {
      mParent.doDeleteShot( mBlk.mId, mBlk, TDStatus.DELETED, true /* mCBleg.isChecked() */ ); // 20261202
    // } else if ( b == mButtonCancel ) {
    }
    dismiss();
  }

}

