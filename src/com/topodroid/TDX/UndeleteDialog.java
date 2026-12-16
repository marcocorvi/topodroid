/* @file UndeleteDialog.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief TopoDroid undelete survey item activity
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDAnalytics;
import com.topodroid.ui.MyDialog;
import com.topodroid.types.LegType;
import com.topodroid.types.PlotType;
// import com.topodroid.types.TDStatus;
import com.topodroid.prefs.TDSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// import android.app.Dialog;
import android.os.Bundle;
import android.content.Context;
// import android.content.Intent;

import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
// import android.widget.AdapterView;
// import android.widget.AdapterView.OnItemClickListener;

import android.view.View;
// import android.view.View.OnClickListener;

class UndeleteDialog extends MyDialog
                     implements View.OnClickListener
                     // , OnItemClickListener
{
  private final static int MAX_STATUS = 5;

  private long mSid;
  private final DataHelper mData;
  private final ShotWindow mParent;
  // private DBlockBuffer mDBlockBuffer = null;
  // private CheckBox     mCBbufferSortByID;

  // private Button mBtnCancel;
  private Button mBtnStatus;

  private UndeleteAdapter mArrayAdapter0 = null;
  private UndeleteAdapter mArrayAdapter1 = null;
  private UndeleteAdapter mArrayAdapter2 = null;
  private UndeleteAdapter mArrayAdapter3 = null;
  private UndeleteAdapter mArrayAdapter4 = null;

  private ListView mList;
  private ArrayList< UndeleteItem > mPlots  = null;
  private ArrayList< UndeleteItem > mShots1 = null; // deleted
  private ArrayList< UndeleteItem > mShots2 = null; // overshoot
  private ArrayList< UndeleteItem > mShots3 = null; // check
  private ArrayList< UndeleteItem > mShots4 = null; // blunder BLUNDER

  private int mStatus;
  private boolean mCanRecover = false;

  // FLAGS
  // private final int RECOVER_SHOTS_DELETED   = 1;
  // private final int RECOVER_SHOTS_OVERSHOOT = 2;
  // private final int RECOVER_SHOTS_CHECK     = 4;
  // private final int RECOVER_SHOTS_BLUNDER   = 8;
  // private final int RECOVER_PLOTS_DELETED   =16;


  /** cstr
   * @param context   context
   * @param parent    parent window
   * @param data      data database
   * @param sid       survey ID
   * @param shots1    deleted shots
   * @param shots2    overshoot-ed shots
   * @param shots3    check shots
   * @param shots4    blunder shots
   * @param plots     deleted plots (plan-profile pairs)
   * @param buffer    data-block buffer (copy/cut and paste)
   * @note the choice of two separate lists of plots: plans and profiles is brittle
   */
  UndeleteDialog( Context context, ShotWindow parent, DataHelper data, long sid,
                         List< DBlock > shots1, List< DBlock > shots2, List< DBlock > shots3, List< DBlock > shots4,
                         List< PlotInfo > plots ) // , DBlockBuffer buffer )
  {
    super( context, null, R.string.UndeleteDialog ); // null app
    mParent = parent;
    mData   = data;
    mSid    = sid;
    // mDBlockBuffer = buffer;
    if ( TDUtil.isNonEmpty(shots1) ) {
      DBlock scan_blk = null;
      long scan_leg_type = -1L;
      mCanRecover = true;
      mShots1 = new ArrayList< UndeleteItem >();
      for ( DBlock b : shots1 ) {
        if ( b.isScan() ) {
          long leg_type = b.getLegType();
          if ( scan_blk == null || ! ( scan_blk.mFrom.equals( b.mFrom ) && scan_leg_type == leg_type ) ) {
            mShots1.add( new UndeleteItem( b.mId,
              String.format(Locale.US, "%d <%s> %.2f %.1f %.1f %s", b.mId, b.Name(), b.mLength, b.mBearing, b.mClino, LegType.getString( b.getLegType() ) ),
              UndeleteItem.UNDELETE_SHOT ) );
            scan_blk = b;
            scan_leg_type = leg_type;
          }
        } else {
          mShots1.add( new UndeleteItem( b.mId,
            String.format(Locale.US, "%d <%s> %.2f %.1f %.1f", b.mId, b.Name(), b.mLength, b.mBearing, b.mClino ),
            UndeleteItem.UNDELETE_SHOT ) );
          scan_blk = null;
        }
      }
    }
    if ( TDUtil.isNonEmpty(shots2) ) {
      mCanRecover = true;
      mShots2 = new ArrayList< UndeleteItem >();
      for ( DBlock b : shots2 ) {
        mShots2.add( new UndeleteItem( b.mId, String.format(Locale.US, "%d %.2f %.1f %.1f", b.mId, b.mLength, b.mBearing, b.mClino ), UndeleteItem.UNDELETE_OVERSHOOT ) );
      }
    }
    if ( TDUtil.isNonEmpty(shots3) ) {
      mCanRecover = true;
      mShots3 = new ArrayList< UndeleteItem >();
      for ( DBlock b : shots3 ) {
        mShots3.add( new UndeleteItem( b.mId, String.format(Locale.US, "%d %.2f %.1f %.1f", b.mId, b.mLength, b.mBearing, b.mClino ), UndeleteItem.UNDELETE_CALIB_CHECK ) );
      }
    }
    if ( TDSetting.mBlunderShot && TDUtil.isNonEmpty(shots4) ) { // BLUNDER
      mCanRecover = true;
      mShots4 = new ArrayList< UndeleteItem >();
      for ( DBlock b : shots4 ) {
        mShots4.add( new UndeleteItem( b.mId, String.format(Locale.US, "%d %.2f %.1f %.1f", b.mId, b.mLength, b.mBearing, b.mClino ), UndeleteItem.UNDELETE_BLUNDER ) );
      }
    }
    if ( plots != null ) {
      int np = plots.size();
      if ( np > 0 && (np%2) == 0 ) {
        mCanRecover = true;
        mPlots  = new ArrayList< UndeleteItem >();
        for ( int k=0; k<np; k++ ) {
          PlotInfo plot = plots.get(k);
          String name = plot.name;
          int len = name.length() - 1;
          name = name.substring( 0, len );
          long plan_id    = -1L;
          long profile_id = -1L;
          if ( plot.type == PlotType.PLOT_PLAN ) { // look
            plan_id = plot.id;
            String name1 = plot.name;
            if ( k+1 < np ) {
              plot = plots.get(k);
              if ( PlotType.isProfile( plot.type ) ) {
                int len1 = name.length(); 
                String name2 = plot.name;
                int len2 = name.length(); 
                if ( len1 == len2 && name1.substring(0,len1).equals( name2.substring(0,len2) ) ) { // coupled plot pair
                  profile_id = plot.id;
                  ++k; // skip profile name;
                }
              }
            }
          } else { 
            profile_id = plot.id;
          }
          String label = null;
          if ( plan_id >= 0 ) {
            if ( profile_id >= 0 ) {
              label = String.format(Locale.US, "%d-%d <%s>", plan_id, profile_id, name );
            } else {
              label = String.format(Locale.US, "%d-. <%s>", plan_id, name );
            }
          } else if (  profile_id >= 0 ) {
            label = String.format(Locale.US, ".-%d <%s>", profile_id, name );
          }
          if ( label != null ) mPlots.add( new UndeleteItem( plan_id, profile_id, label, UndeleteItem.UNDELETE_PLOT ) );
        }
      }
    }
  }

  /** implements user taps
   * @param v   tapped view
   */
  @Override
  public void onClick(View v) 
  {
    // TDLog.v( "UndeleteDialog onClick() " + v.getId() );
    if ( v.getId() == R.id.button_status ) {
      incrementStatus( );
      return;
    } else if ( TDSetting.mResetIDs && v.getId() == R.id.button_ids ) {
      resetIds();
    } else if ( v.getId() == R.id.button_ok ) {
      recoverData();
    // } else if ( mDBlockBuffer != null && mDBlockBuffer.size() > 0 ) { 
    //   TDLog.v("BUFFER append: size " + mDBlockBuffer.size() );
    //   if ( v.getId() == R.id.button_buffer_copy ) {
    //     appendBuffer( );
    //   } else if ( v.getId() == R.id.button_buffer_move ) {
    //     appendBuffer( );
    //     mDBlockBuffer.clear();
    //   }
    } else {
      // TDLog.v( "UndeleteDialog onClick()" );
    }
    dismiss();
  }

  // @Override
  // public void onItemClick(AdapterView<?> parent, View view, int pos, long index)
  // {
  //   switch ( mStatus ) {
  //     case 0:
  //       mPlots.get( pos ).flipFlag();
  //       break;
  //     case 1:
  //       mShots1.get( pos ).flipFlag();
  //       break;
  //     case 2:
  //       mShots2.get( pos ).flipFlag();
  //       break;
  //     case 3:
  //       mShots3.get( pos ).flipFlag();
  //       break;
  //   }
  //   updateList();
  // }

  // /** move the data from the buffer to the survey - the buffer is not cleared 
  //  */
  // private void appendBuffer( )
  // {
  //   TopoDroidApp.updateAnalytic( TDAnalytics.MULTIPASTE );
  //   // TDLog.v("Append buffer " + mDBlockBuffer.size() );
  //   if ( mDBlockBuffer == null || mDBlockBuffer.size() == 0 ) return;
  //   if ( mCBbufferSortByID.isChecked() ) mDBlockBuffer.sort();
  //   long bid = -1L;
  //   for ( DBlock blk : mDBlockBuffer.getBuffer() ) {
  //     if ( bid == -1L ) {
  //       bid = mData.insertDBlockShot( mSid, blk );
  //     } else {
  //       mData.insertDBlockShot( mSid, blk );
  //     }
  //   }
  //   if ( bid >= 0 ) mParent.renumberShotsFrom( bid ); // 20251205
  //   mParent.updateDisplay(); // this recomputes DistoX accuracy
  // }


  /** reset shots ids
   */
  private void resetIds()
  {
    mData.resetIds( mSid );
    mParent.updateDisplay();
  }

  /** recover a shot or a plot
   */
  private void recoverData()
  {
    boolean update = false;
    switch ( mStatus ) {
      case 0:
        if ( mPlots != null ) {
          for ( UndeleteItem item : mPlots ) if ( item.flag ) {
            if ( item.id  >= 0 ) mData.undeletePlot( item.id, mSid );
            if ( item.id2 >= 0 ) mData.undeletePlot( item.id2, mSid );
          }
        }
        break;
      case 1:
        if ( mShots1 != null ) {
          for ( UndeleteItem item : mShots1 ) if ( item.flag ) {
            update = true;
            mData.undeleteShot( item.id, mSid );
          }
        }
        break;
      case 2:
        if ( mShots2 != null ) {
          for ( UndeleteItem item : mShots2 ) if ( item.flag ) {
            update = true;
            mData.undeleteShot( item.id, mSid );
          }
        }
        break;
      case 3:
        if ( mShots3 != null ) {
          for ( UndeleteItem item : mShots3 ) if ( item.flag ) {
            update = true;
            mData.undeleteShot( item.id, mSid );
          }
        }
        break;
      case 4: // BLUNDER
        if ( /* TDSetting.mBlunderShot && */ mShots4 != null ) { 
          for ( UndeleteItem item : mShots4 ) if ( item.flag ) {
            update = true;
            mData.undeleteShot( item.id, mSid );
          }
        }
        break;
    }
    if ( update ) {
      mParent.updateDisplay(); // this recomputes DistoX accuracy
    }
  }

  @Override
  public void onCreate(Bundle savedInstanceState)
  {
    super.onCreate( savedInstanceState );

    initLayout(R.layout.undelete_dialog, R.string.undelete_text );

    if ( mPlots  != null ) mArrayAdapter0 = new UndeleteAdapter( mContext, this, R.layout.undelete_row, mPlots );
    if ( mShots1 != null ) mArrayAdapter1 = new UndeleteAdapter( mContext, this, R.layout.undelete_row, mShots1 );
    if ( mShots2 != null ) mArrayAdapter2 = new UndeleteAdapter( mContext, this, R.layout.undelete_row, mShots2 );
    if ( mShots3 != null ) mArrayAdapter3 = new UndeleteAdapter( mContext, this, R.layout.undelete_row, mShots3 );
    if ( /* TDSetting.mBlunderShot && */ mShots4 != null ) mArrayAdapter4 = new UndeleteAdapter( mContext, this, R.layout.undelete_row, mShots4 );

    mList = (ListView) findViewById(R.id.list_undelete);
    // mList.setOnItemClickListener( this );
    mList.setDividerHeight( 2 );

    // mBtnCancel = (Button) findViewById( R.id.button_cancel );
    // mBtnCancel.setOnClickListener( this );
    ( (Button) findViewById( R.id.button_cancel ) ).setOnClickListener( this );

    mBtnStatus = (Button) findViewById( R.id.button_status );
    if ( mCanRecover ) {
      mBtnStatus.setOnClickListener( this );
      ((Button) findViewById( R.id.button_ok )).setOnClickListener( this );
    } else {
      mList.setVisibility( View.GONE );
      mBtnStatus.setVisibility( View.GONE );
      ((Button) findViewById( R.id.button_ok )).setVisibility( View.GONE );
    }
    if ( TDLevel.overExpert && TDSetting.mResetIDs ) {
      ((Button) findViewById( R.id.button_ids )).setOnClickListener( this );
    } else {
      ((Button) findViewById( R.id.button_ids )).setVisibility( View.GONE );
    }

    // mCBbufferSortByID = (CheckBox) findViewById( R.id.buffer_sorted );
    // LinearLayout layout_buffer = (LinearLayout)findViewById( R.id.buffer );
    // if ( mDBlockBuffer != null ) {
    //   int buffer_size = mDBlockBuffer.size();
    //   // TDLog.v("non-null buffer: size " + buffer_size );
    //   if ( buffer_size > 0 ) {
    //     TextView text_buffer = (TextView)findViewById( R.id.text_buffer );
    //     text_buffer.setText( String.format( resString( R.string.buffer_size ), buffer_size ) );
    //     ((Button) findViewById( R.id.button_buffer_copy )).setOnClickListener( this );
    //     ((Button) findViewById( R.id.button_buffer_move )).setOnClickListener( this );
    //   } else {
    //     layout_buffer.setVisibility( View.GONE );
    //   }
    // } else {
    //   // TDLog.v("null buffer" );
    //   layout_buffer.setVisibility( View.GONE );
    // }

    mStatus = 0;
    incrementStatus(); // calls updateList();
  }

  /** update the list of non-deletable items: switch adapter according to the status
   */
  private void updateList()
  {
    switch ( mStatus ) {
      case 0:
        if ( mArrayAdapter0 != null ) {
          mBtnStatus.setText( R.string.undelete_plot );
          mList.setAdapter( mArrayAdapter0 );
        }
        break;
      case 1:
        if ( mArrayAdapter1 != null ) {
          mBtnStatus.setText( R.string.undelete_shot );
          mList.setAdapter( mArrayAdapter1 );
        }
        break;
      case 2:
        if ( mArrayAdapter2 != null ) {
          mBtnStatus.setText( R.string.undelete_overshoot );
          mList.setAdapter( mArrayAdapter2 );
        }
        break;
      case 3:
        if ( mArrayAdapter3 != null ) {
          mBtnStatus.setText( R.string.undelete_check );
          mList.setAdapter( mArrayAdapter3 );
        }
        break;
      case 4: // BLUNDER
        if ( /* TDSetting.mBlunderShot && */ mArrayAdapter4 != null ) {
          mBtnStatus.setText( R.string.undelete_blunder );
          mList.setAdapter( mArrayAdapter4 );
        }
        break;
    }
    // mList.invalidate( );
  }

  /** switch status cyclically
   */
  private void incrementStatus( )
  {
    if ( ! mCanRecover ) return;
    for ( int k=0; k<MAX_STATUS; ++k) {
      mStatus = (mStatus + 1) % MAX_STATUS;
      if ( mStatus == 0 ) {
        if ( mPlots != null ) break;
      } else if ( mStatus == 1 ) {
        if ( mShots1 != null ) break;
      } else if ( mStatus == 2 ) {
        if ( mShots2 != null ) break;
      } else if ( mStatus == 3 ) {
        if ( mShots3 != null ) break;
      } else if ( mStatus == 4 ) { // BLUNDER
        if ( /* TDSetting.mBlunderShot && */ mShots4 != null ) break;
      }
    }
    // TDLog.v( "Undelete status " + mStatus );
    updateList();
  }

}
