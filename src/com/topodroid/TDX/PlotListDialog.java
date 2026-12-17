/* @file PlotListDialog.java
 *
 * @author marco corvi
 * @date nov 2011
 *
 * @brief TopoDroid survey plot listing
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDUtil;
import com.topodroid.types.TDStatus;
import com.topodroid.ui.MyDialog;
// import com.topodroid.ui.ListItemAdapter;
import com.topodroid.types.PlotType;

import java.util.List;
// import java.util.ArrayList;

import android.os.Bundle;
// import android.app.Dialog;

import android.content.Context;
import android.content.res.Resources;

import android.view.View;
// import android.view.View.OnClickListener;

import android.widget.ArrayAdapter;
// import android.widget.ListView;
import android.widget.GridView;
import android.widget.Button;

import android.widget.TextView;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
// import android.widget.AdapterView.OnItemLongClickListener;

/** PlotListDialog is called by
 *  - ShotWindow to open a plot / create a new plot
 *  - DrawingWindow to switch plot
 */
class PlotListDialog extends MyDialog
                     implements OnItemClickListener
                     // , OnItemLongClickListener
                     , View.OnClickListener
{
  private final ShotWindow    mParent;
  private final DrawingWindow mParent2;
  private ArrayAdapter<String> mArrayAdapterS;
  private ArrayAdapter<String> mArrayAdapterP;
  // private ListItemAdapter mArrayAdapter;
  private Button mBtnPlotNew;
  private Button mBtnClose;
  private Button mBtnBack;

  private final boolean mDoNew;

  /* FIXME_SKETCH_3D *
  private Button mBtnSketch3dNew;
   * END_SKETCH_3D */
  private int mPlotS = 0; // not useful, but it's ok
  private int mPlotP = 0; // not useful, but it's ok

  // private ListView mList;
  private GridView mListP;
  private GridView mListS;

  /** cstr
   * @param context   context
   * @param parent    survey data window parent
   * @param app       TopoDroid app - for PlotNewDialog
   * @param parent2   plot window (second) parent
   */
  PlotListDialog( Context context, ShotWindow parent, TopoDroidApp app, DrawingWindow parent2 )
  {
    super( context, app, R.string.PlotListDialog ); 
    mParent  = parent;
    mParent2 = parent2;
    mDoNew = ( mParent2 == null );
    // TDLog.v("plot list new: new " + mDoNew );
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) 
  {
    super.onCreate(savedInstanceState);
    initLayout( R.layout.plot_list_dialog, R.string.title_scraps );
    mArrayAdapterS = new ArrayAdapter<>( mContext, R.layout.message );
    mArrayAdapterP = new ArrayAdapter<>( mContext, R.layout.message );
    // mArrayAdapter = new ListItemAdapter( mContext, R.layout.message );

    mListP = (GridView) findViewById(R.id.list_plan);
    mListP.setOnItemClickListener( this );
    mListP.setHorizontalSpacing( 2 );

    mListS = (GridView) findViewById(R.id.list_profile);
    mListS.setOnItemClickListener( this );
    mListS.setHorizontalSpacing( 2 );

    mBtnPlotNew = (Button) findViewById(R.id.plot_new);
    mBtnClose   = (Button) findViewById(R.id.btn_close);
    mBtnBack    = (Button) findViewById(R.id.btn_back);

    if ( mDoNew ) {
      mBtnPlotNew.setOnClickListener( this );
      mBtnClose.setVisibility( View.GONE );
    } else {
      mBtnPlotNew.setEnabled( false );
      mBtnPlotNew.setVisibility( View.GONE );
      mBtnClose.setOnClickListener( this );
    }
    mBtnBack.setOnClickListener( this );

    /* FIXME_SKETCH_3D *
      mBtnSketch3dNew = (Button) findViewById(R.id.sketch3d_new);
      if ( TopoDroidApp.mSketches && mDoNew ) {
        mBtnSketch3dNew.setOnClickListener( this );
      } else {
        mBtnSketch3dNew.setEnabled( false );
        mBtnSketch3dNew.setVisibility( View.GONE );
        // mBtnSketch3dNew.  <-- hide
      }
     * END_SKETCH_3D */
    // // mBtnSketch3dNew.setEnabled( false );

    updateList();
    mListP.setAdapter( mArrayAdapterP );
    mListS.setAdapter( mArrayAdapterS );
  }

  /** update/populate the list of plots
   */
  private void updateList()
  {
    if ( TopoDroidApp.mData != null && TDInstance.sid >= 0 ) {
      // setTitle( R.string.title_scraps );

      Resources res = TDInstance.getResources();

      List< PlotInfo > list = TopoDroidApp.mData.selectAllPlots( TDInstance.sid, TDStatus.NORMAL ); 
      /* FIXME_SKETCH_3D *
        List< Sketch3dInfo > slist = null;
        if ( TopoDroidApp.mSketches ) {
          slist = TopoDroidApp.mData.selectAllSketches( TDInstance.sid, TDStatus.NORMAL );
        }
      if ( TDUtil.isEmpty(list)  && TDUtil.isEmpty(slist) ) 
       * END_SKETCH_3D */
      // TDLog("DistoX-PLOT", "list size " + list.size() );
      if ( TDUtil.isEmpty(list) )
      {
        TDToast.make( R.string.no_plots );
        dismiss();
      }
      // mList.setAdapter( mArrayAdapter );
      mArrayAdapterS.clear();
      mArrayAdapterP.clear();
      // mArrayAdapter.add( resString(R.string.back_to_survey) );
      mPlotS = mPlotP = 0;
      int other = 0;
      for ( PlotInfo item : list ) {
        // if ( item.type == PlotType.PLOT_PLAN /* || item.type == PlotType.PLOT_EXTENDED */ ) 
        if ( PlotType.isProfile( item.type ) )
        {
          String name = item.name.substring( 0, item.name.length() - 1 );
          mArrayAdapterS.add( PlotType.plotTypeString( name, item.type, res ) );
          ++mPlotS;
        } else if ( PlotType.isPlan( item.type ) ) {
          String name = item.name.substring( 0, item.name.length() - 1 );
          mArrayAdapterP.add( PlotType.plotTypeString( name, (int)PlotType.PLOT_PLAN, res ) );
          ++mPlotP;
        } else ++other;
      }
      TDLog.v("Added " + mPlotP + " plan, " + mPlotS + " profile, " + other + " others" );
      /* FIXME_SKETCH_3D *
        if ( slist != null ) {
          for ( Sketch3dInfo sketch : slist ) {
            mArrayAdapter.add(
              String.format( PlotType.plotTypeString( name, (int)PlotType.PLOT_SKETCH_3D, res ) );
          }
        }
       * END_SKETCH_3D */
    // } else {
    //   // TDLog.Log( TDLog.LOG_PLOT, "null data or survey (" + TDInstance.sid + ")" );
    }
  }
 
  /** implements click listener
   * @param v tapped view
   */
  // @Override
  public void onClick(View v) 
  {
    Button b = (Button) v;
    if ( b == mBtnPlotNew ) {
      int which = -1; // select which in the dialog
      // TDLog.v( "plot list dialog onClick() NEW ");
      if ( TDInstance.isSurveyImmutable() ) return; // IMMUTABLE
      hide();
      if ( mParent != null ) {
        int idx = 1 + TopoDroidApp.mData.maxPlotIndex( TDInstance.sid );
        new PlotNewDialog( mContext, mApp, mParent, idx, null, -1, -1, which ).show();
      }
    } else if ( b == mBtnClose ) {
      // TDLog.v( "plot list dialog onClick() CLOSE ");
      if ( mParent2 != null ) {
        mParent2.doClose();
      }
    } else if ( b == mBtnBack ) {
      // TDLog.v( "plot list dialog onClick() BACK ");
      /* nothing */
    /* FIXME_SKETCH_3D *
    } else if ( TopoDroidApp.mSketches && b == mBtnSketch3dNew ) {
      if ( mParent != null ) {
        // new Sketch3dNewDialog( mContext, mParent, mApp ).show();
        new Sketch3dNewDialog( mContext, mParent ).show();
      }
     * END_SKETCH_3D */

    // } else if ( b == mBtnBack ) {
    //   /* nothing */
    } else {
      TDLog.v( "plot list dialog onClick() UNKNOWN ");
    }
    dismiss();
  }

  // ---------------------------------------------------------------
  // list items click

  // @Override 
  // public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id)
  // {
  //   CharSequence item = ((TextView) view).getText();
  //   String value = item.toString();
  //   // String[] st = value.split( " ", 3 );
  //   int from = value.indexOf('<');
  //   int to = value.lastIndexOf('>');
  //   String plot_name = value.substring( from+1, to );
  //   String plot_type = value.substring( to+2 );
  //   mParent.startPlotDialog( plot_name, plot_type ); // context of current SID
  //   dismiss();
  //   return true;
  // }

  /** implements item click listener
   * @param parent    view parent container
   * @param view      clicked item view
   * @param position  position of the item in the container
   * @param id        item id (?)
   */
  @Override 
  public void onItemClick(AdapterView<?> parent, View view, int position, long id)
  {
    if ( ! ( view instanceof TextView ) ) {
      TDLog.e("plot list view instance of " + view.toString() );
      return;
    }
    String value = ((TextView) view).getText().toString();
    // TDLog.Log(  TDLog.LOG_INPUT, "PlotList dialog item click() " + value );

    // int from = value.indexOf('<');
    // if ( from < 0 ) return;
    int to = value.lastIndexOf(':');
    int plots = ( parent == mListP )? mPlotP : mPlotS;
    if ( position < plots ) {
      // String plot_name = value.substring( from+1, to );
      String plot_name = value.substring( 0, to );
      String type = value.substring( to+2 );
      long plot_type = PlotType.stringToPlotType( type );
      TDLog.v("open plot " + plot_name + " type " + type + " " + plot_type );

      if ( mParent != null ) {
        ShotWindow.startExistingPlot( mParent, plot_name, plot_type, null ); // context of current SID
      } else {
        mParent2.switchNameAndType( plot_name, plot_type ); // context of current SID
      }
    /* FIXME_SKETCH_3D *
    } else {
      if ( mParent != null ) {
        String sketch_name = value.substring( from+1, to );
        mParent.startSketchWindow( sketch_name ); // context of current SID
      }
     * END_SKETCH_3D */
    }
    dismiss();
  }

}
