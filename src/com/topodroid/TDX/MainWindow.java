/* @file MainWindow.java
 *
 * @author marco corvi
 * @date may 2012
 *
 * @brief TopoDroid main class: survey/calib list
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDFile;
import com.topodroid.util.TDsafUri;
import com.topodroid.util.TDTag;
import com.topodroid.util.TDColor;
import com.topodroid.util.TDRequest;
import com.topodroid.util.TDLocale;
import com.topodroid.util.TDUtil;
import com.topodroid.util.TDString;
import com.topodroid.util.CWDfolder;
import com.topodroid.util.TDAnalytics;
import com.topodroid.util.TDLock;
import com.topodroid.util.StringPair;
import com.topodroid.util.TDio;
// import com.topodroid.util.TDVersion;
import com.topodroid.types.ExportInfo;

import com.topodroid.ui.MyButton;
import com.topodroid.ui.MyHorizontalListView;
import com.topodroid.ui.MyHorizontalButtonView;
import com.topodroid.ui.ListItemAdapter;
import com.topodroid.help.HelpDialog;
import com.topodroid.help.UserManualActivity;
import com.topodroid.help.UserManDownload;
import com.topodroid.prefs.TDSetting;
import com.topodroid.prefs.TDPrefCat;
import com.topodroid.dev.DeviceUtil;
import com.topodroid.inport.ImportData;
import com.topodroid.inport.ImportBricCsvTask;
import com.topodroid.inport.ImportCavwayCsvTask;
import com.topodroid.inport.ImportCompassTask;
import com.topodroid.inport.ImportVisualTopoTask;
import com.topodroid.inport.ImportTherionTask;
// import com.topodroid.inport.ImportPocketTopoTask;
import com.topodroid.inport.ImportSurvexTask;
import com.topodroid.inport.ImportWallsTask;
import com.topodroid.inport.ImportTRobotTask;
// import com.topodroid.inport.ImportCaveSniperTask;
import com.topodroid.inport.ImportZipTask;
// import com.topodroid.inport.ImportDialog;
// import com.topodroid.inport.ImportDatDialog;
// import com.topodroid.inport.ImportTroDialog;

import com.topodroid.TDX.TDToast;

import com.topodroid.mag.WorldMagneticModel;

// import java.io.File;
import java.io.FileInputStream;
// import java.io.InputStreamReader;
// import java.io.FileFilter;
import java.io.FileReader;
import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;

import java.util.List;
import java.util.ArrayList;

import android.app.Activity;
import android.app.Dialog;

import android.os.Environment;
import android.os.Bundle;
import android.os.Handler;
import android.os.ParcelFileDescriptor;

import android.content.Context;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.DialogInterface;
import android.content.DialogInterface.OnCancelListener;
import android.content.DialogInterface.OnDismissListener;
import android.content.ActivityNotFoundException;
import android.content.res.Resources;
import android.content.res.Configuration;
import android.content.pm.PackageManager;

// import android.provider.Settings;
import android.provider.DocumentsContract;

import android.database.Cursor;

import android.net.Uri;

import android.widget.TextView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import android.view.View;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.AdapterView.OnItemLongClickListener;

import android.text.Editable;
import android.text.TextWatcher;

import android.graphics.drawable.BitmapDrawable;
import android.graphics.PointF;
import android.graphics.Color;


import java.util.Locale;

// import java.io.File;

/*
  Method m = device.getClass().getMethod( "createRfcommSocket", new Class[] (int.class) );
  socket = (BluetoothSocket) m.invoke( device, 2 );
  socket.connect();
*/

public class MainWindow extends Activity // MyActivity
                        implements OnItemClickListener
                        , OnItemLongClickListener
                        , View.OnClickListener
                        // , View.OnLongClickListener
                        , OnCancelListener
                        , OnDismissListener
                        , IExporter // EXPORT
{
  private TopoDroidApp mApp;
  // private boolean mApp_mCosurvey = false; // IF_COSURVEY
  // private int mApp_mCheckPerms;

  private int mRequestPermissionTime = 0;

  private Activity mActivity = null;
  private boolean onMenu; // whether menu is displaying

  // private LinearLayout mTdLayout;
  // private RelativeLayout mRelLayout;
  // private ListView mList;

  // private ArrayAdapter<String> mArrayAdapter;
  private ListItemAdapter mArrayAdapter;

  private LinearLayout mSearchLayout; // survey search bar
  private EditText mSearchText;
  private final SurveyFilter mSurveyFilter = new SurveyFilter();

  private Button[] mButton1;
  /** device buttons */
  private BitmapDrawable  mButtonDistoX0;
  private BitmapDrawable  mButtonDistoX1;
  private BitmapDrawable  mButtonDistoX2;
  private BitmapDrawable  mButtonDistoX3;
  private BitmapDrawable  mButtonSap5;
  private BitmapDrawable  mButtonSap6;
  private BitmapDrawable  mButtonBric4;
  // private BitmapDrawable  mButtonBric5;
  private BitmapDrawable  mButtonCavwayX1;
  private BitmapDrawable  mButtonDiscoX;
  private BitmapDrawable  mButtonJedeye;

  private BitmapDrawable  mButtonMenu;
  private BitmapDrawable  mButtonMenuFilter;

  private final  int BTN_DEVICE = 0;

  private static final int[] izons = {
                          R.drawable.iz_disto2b, // iz_disto,
                          R.drawable.iz_plus,
                          R.drawable.iz_import,
                          R.drawable.iz_tools,   // iz_palette
                          R.drawable.iz_3d,      // CAVE3D
                          R.drawable.iz_manager, // THMANAGER
                          R.drawable.iz_plot     // TH2EDIT
                          // R.drawable.iz_database
			  // R.drawable.iz_empty // EMPTY
                          };

  private static final int[] menus = {
                          R.string.menu_exit,
                          R.string.menu_cwd,
                          R.string.menu_search,
                          R.string.menu_palette,
                          // R.string.menu_logs, // NO_LOGS
			  // R.string.menu_backups, // CLEAR_BACKUPS
                          // R.string.menu_join_survey,
			  // R.string.menu_updates, // UPDATES
                          R.string.menu_bulkops, // EXPORT
                          R.string.menu_about,
                          R.string.menu_options,
                          R.string.menu_help,
                          };

  private static final int[] help_icons = { R.string.help_device,
                          R.string.help_add_topodroid,
                          R.string.help_import,
                          R.string.help_symbol,
                          R.string.help_cave3d,
                          R.string.help_therion, // THMANAGER
                          R.string.help_drawing, // TH2EDIT
                          // R.string.help_database
                          };
  private static final int[] help_menus = {
                          R.string.help_close_app,
                          R.string.help_cwd,
                          R.string.help_search_surveys,
                          R.string.help_symbol,
                          // R.string.help_log, // NO_LOGS
			  // R.string.help_backups, // CLEAR_BACKUPS
                          // R.string.help_join_survey,
                          // R.string.help_updates, // UPDATES
                          R.string.help_bulkops_surveys, // EXPORT
                          R.string.help_info_topodroid,
                          R.string.help_prefs,
                          R.string.help_help,
                        };

  private static final int HELP_PAGE = R.string.MainWindow;

  // -------------------------------------------------------------
  private boolean say_no_survey   = true;
  private boolean say_BT_not_enabled = true; // whether to say that BT is not enabled
  private boolean do_check_bt     = true;     // one-time bluetooth check sentinel

  static private boolean mPaletteButtonEnabled = false;
  static void enablePaletteButton() { mPaletteButtonEnabled = true; }

  // -------------------------------------------------------------------

  /** @return the application
   */
  public TopoDroidApp getApp() { return mApp; }
    
  /** update the display
   */
  public void updateDisplay( )
  {
    if ( TopoDroidApp.mData != null ) {
      List< String > list = TopoDroidApp.mData.selectAllSurveys();
      updateList( list );
      if ( /* (! TopoDroidApp.sayDialogR()) && */ say_no_survey && TDUtil.isEmpty(list) ) { // PRIVATE_STORAGE = false: sayDialogR was commented
        say_no_survey = false;
        TDToast.make( R.string.no_survey );
      } 
    } else {
      TDLog.e("MAIN update display: null Data Helper" );
    }
  }

  /** update the list of surveys
   * @param list   new list of survey names
   */
  private void updateList( List< String > list )
  {
    mArrayAdapter.clear();
    list = applySurveyFilter( list );
    if ( list.size() > 0 ) {
      for ( String item : list ) {
        mArrayAdapter.add( item );
      }
    }
  }

  /** apply the survey filter to a list of surveys
   * @param list   input list of surveys
   * @return the filtered list 
   */
  public List< String > applySurveyFilter( List<String> list )
  {
    if ( mSurveyFilter == null || mSurveyFilter.isEmpty() ) return list;
    return mSurveyFilter.apply( list );
  }

  // ---------------------------------------------------------------
  // list items click

  private void startDistoXActivity()
  {
    if ( DeviceUtil.hasAdapter() ) {
      if ( DeviceUtil.isAdapterEnabled() ) {
        // TDLog.Debug( "Main start device window");
        startActivity( new Intent( Intent.ACTION_VIEW ).setClass( mActivity, DeviceActivity.class ) );
      } else {
        TDToast.makeBad( R.string.not_enabled );
      }
    } else {
      TDToast.makeBad( R.string.no_bt );
    }
  }

  private void startSurveyDialog()
  {
    if ( ! DataHelper.isDBready() ) { // issue 168
      TDToast.makeWarn( R.string.db_not_ready );
      return;
    }
    mApp.setSurveyFromName( null, SurveyInfo.DATAMODE_NORMAL, true, true ); // new-survey dialog: tell app to clear survey name and id
    (new SurveyNewDialog( mActivity, this, -1, -1, null )).show(); 
  }

  // @Override
  // public boolean onLongClick( View view )
  // {
  //   if ( view != mButton1[2] ) return false; // IMPORT ZIP
  //   // TDFile.ExtensionFilter ext_filter = new TDFile.ExtensionFilter( TDPath.getImportTypes() );
  //   // int len = filenames.size() + zipnames.size();
  //   // selectImportFromDialog();
  //   // ImportData import_data = new ImportData();
  //   mImportData = new ImportData();
  //   doImport( TDConst.mSurveyImportTypes[0], mImportData ); // ZIP
  //   return true;
  // }

  // private void selectImportFromDialog() // IMPORT directly from dialog
  // {
  //   // File[] files = TDPath.getImportFiles();
  //   File[] zips  = TDPath.getZipFiles();
  //   // int len = ( ( files != null )? files.length : 0 ) + ( ( zips != null )? zips.length : 0 );
  //   int len = ( zips != null )? zips.length : 0;
  //   if ( len > 0 ) {
  //     // (new ImportDialog( mActivity, this, files, zips )).show();
  //     (new ImportDialog( mActivity, this, zips )).show();
  //   } else {
  //     TDToast.makeWarn( R.string.import_none );
  //   }
  // }

  @Override
  public void onClick(View view)
  { 
    // TDLog.v( "Main on click " + view.toString() );
    if ( onMenu ) {
      closeMenu();
      return;
    }
    Intent intent;
    // int status = mStatus;
    Button b0 = (Button)view;

    if ( b0 == mMenuImage ) {
      if ( mMenu.getVisibility() == View.VISIBLE ) {
        mMenu.setVisibility( View.GONE );
        onMenu = false;
      } else {
        mMenu.setVisibility( View.VISIBLE );
        onMenu = true;
      }
      // updateDisplay();
      return;
    }

    int k1 = 0;
    int k2 = 0;
    {
      if ( k1 < mNrButton1 && b0 == mButton1[k1++] ) { // mBtnDevice
        startDistoXActivity();
      } else if ( k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // NEW SURVEY
        startSurveyDialog();
      } else if ( k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // IMPORT
        // select Import From Provider();
        (new ImportDialogShot( this, this, TDConst.mSurveyImportTypes, R.string.title_import_shot )).show();
      } else if ( k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // PALETTE
	if ( mPaletteButtonEnabled ) {
          SymbolEnableDialog dlg = new SymbolEnableDialog( mActivity );
	  dlg.anchorTop();
	  dlg.show();
        } else {
	  TDToast.makeBad( R.string.warning_no_palette );
	}
      } else if ( TDLevel.overNormal && k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // CAVE3D
        TopoDroidApp.updateAnalytic( TDAnalytics.CAVE3D );
        // int check = TDVersion.checkCave3DVersion( this );
        // if ( check < 0 ) {
        //   TDToast.makeBad( R.string.no_cave3d );
        // } else { // start Cave3D even if the version is below required minimum
          try {
            // FIXME_CAVE3D intent = new Intent( "Cave3D.intent.action.Launch" );
            intent = new Intent( Intent.ACTION_VIEW ).setClass( this, com.topodroid.TDX.TopoGL.class );
            startActivity( intent );
          } catch ( ActivityNotFoundException e ) {
            TDToast.makeBad( R.string.no_cave3d );
          }
        // }
      } else if ( TDLevel.overExpert && k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // THERION MANAGER TdManager
        TopoDroidApp.updateAnalytic( TDAnalytics.TD_MANAGER );
        try {
          intent = new Intent( Intent.ACTION_VIEW ).setClass( this, com.topodroid.tdm.TdManagerActivity.class );
          startActivity( intent );
        } catch ( ActivityNotFoundException e ) {
          // TDToast.makeBad( R.string.no_thmanager );
          TDLog.e( "Main TdManager not started" );
        }
      } else if ( TDLevel.overExpert && TDSetting.mTh2Edit && k1 < mNrButton1 && b0 == mButton1[k1++] ) {  // TH2EDIT DRAWING
        TopoDroidApp.updateAnalytic( TDAnalytics.TH2_EDIT );
        try {
          Intent plotIntent = new Intent( Intent.ACTION_VIEW ).setClass( this,  DrawingWindow.class );
          plotIntent.putExtra( TDTag.TOPODROID_SURVEY_ID, -1L );
          startActivity( plotIntent );
        } catch ( ActivityNotFoundException e ) {
          // TDToast.makeBad( R.string.no_thmanager );
          TDLog.e( "Main Th2-edit not started" );
        }
      }
    }
    // if ( status != mStatus ) {
    //   updateDisplay( );
    // }
  }

  // splitSurvey invokes this method with args: null, 0, old_sid, old_id
  //
  private void startSurvey( String value, int mustOpen ) // , long old_sid, long old_id )
  {
    TDLock.waitSurveyLock( value );
    mApp.setSurveyFromName( value, -1, true, true ); // open survey activity: tell app to update survey name+id
    Intent surveyIntent = new Intent( Intent.ACTION_VIEW ).setClass( this, SurveyWindow.class );
    surveyIntent.putExtra( TDTag.TOPODROID_SURVEY, mustOpen );
    // surveyIntent.putExtra( TDTag.TOPODROID_OLDSID, old_sid );
    // surveyIntent.putExtra( TDTag.TOPODROID_OLDID,  old_id );
    mActivity.startActivity( surveyIntent );
  }

  // TODO this could belong to TopoDroidApp
  void startSplitSurvey( long old_sid, long old_id, String old_survey )
  {
    TopoDroidApp.updateAnalytic( TDAnalytics.SHOT_SPLIT );
    TDLog.v( "Main split survey " + TDInstance.survey );
    mApp.setSurveyFromName( null, SurveyInfo.DATAMODE_NORMAL, true, true ); // FIXME CO-SURVEY
    (new SurveyNewDialog( mActivity, this, old_sid, old_id, old_survey )).show(); // WITH SPLIT
  }

  /** start to move survey data to a new survey
   * @param old_sid    source survey ID
   * @param old_id     start data ID
   * @param new_survey name of the new survey
   */
  void startMoveSurvey( long old_sid, long old_id, String new_survey, String old_survey )
  {
    TopoDroidApp.updateAnalytic( TDAnalytics.SHOT_MOVE );
    TDLog.v( "Main move survey " + TDInstance.survey );
    TDLock.waitSurveyLock( new_survey ); // FIXME it should lock also the name of old_sid 
    if ( mApp.moveSurveyData( old_sid, old_id, new_survey ) ) {
      mApp.setSurveyFromName( null, SurveyInfo.DATAMODE_NORMAL, true, true ); // FIXME CO-SURVEY
    } 
    TDLock.releaseSurveyLock( new_survey );
    TDLock.releaseSurveyLock( old_survey );
  }

  /** react to a user long tap on an item in the survey list or on a menu
   * @param parent   view container
   * @param view     tapped view
   * @param pos      entry position
   * @param id       ???
   */
  @Override 
  public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id)
  {
    if ( onMenu ) {
      closeMenu();
      return true;
    }
    CharSequence item = ((TextView) view).getText();
    startSurvey( item.toString(), 0 ); // , -1, -1 );
    return true;
  }

  /** open a survey
   * @param name survey name
   */
  void doOpenSurvey( String name )
  {
    TDLock.waitSurveyLock( name );
    mApp.setSurveyFromName( name, -1, true, true ); // open survey: tell app to update survey name+id
    Intent intent = new Intent( this, ShotWindow.class );
    intent.setAction( Intent.ACTION_VIEW ); // SDK-35
    startActivity( intent );
  }

  /** react to a user tap on an entry in the survey list
   * @param parent   view container
   * @param view     tapped view
   * @param pos      entry position
   * @param id       ???
   */
  @Override 
  public void onItemClick(AdapterView<?> parent, View view, int pos, long id)
  {
    if ( mMenu == (ListView)parent ) {
      handleMenu( pos );
      return;
    }
    if ( onMenu ) {
      closeMenu();
      return;
    }

    if ( ! ( view instanceof TextView ) ) {
      TDLog.e("Main view instance of " + view.toString() );
      return;
    }
    final CharSequence item = ((TextView) view).getText();
    // if ( TDInstance.isDeviceSap() ) {
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), R.string.sap_warning,
    //     new DialogInterface.OnClickListener() {
    //       @Override public void onClick( DialogInterface dialog, int btn ) { startShotWindow( item ); }
    //     }
    //   );
    // } else {
      startShotWindow( item );
    // }
  }

  /** start the shot window activity
   * @param item   survey name
   */
  private void startShotWindow( CharSequence item )
  {
    String name = item.toString();
    TDLock.waitSurveyLock( name );
    mApp.setSurveyFromName( name, -1, true, true ); 
    Intent intent = new Intent( this, ShotWindow.class );
    intent.setAction( Intent.ACTION_VIEW ); // SDK-35
    startActivity( intent );
  }

  /** default window title: current work directory
   */
  public void setTheTitle()
  {
    // setTitle( getResources().getString( R.string.app_name ) + ": " + TDInstance.cwd );
    // setTitle( // mApp.getConnectionStateTitleStr() + TDInstance.cwd ); // IF_COSURVEY
    setTitle( TDInstance.cwd );
    setTitleColor( TDColor.TITLE_NORMAL );
    // TDLog.v( "Main set title <" + mApp.getConnectionStateTitleStr() + title + ">" );
  }
    

  // ---------------------------------------------------------------
  // FILE IMPORT

  /** set the title while importing a survey from file
   */
  private void setTitleImport()
  {
    mActivity.setTitle( R.string.import_title );
    mActivity.setTitleColor( TDColor.CONNECTED );
  }

  public void importZipFile( String filename )
  {
    if ( ! filename.toLowerCase( Locale.getDefault() ).endsWith(".zip") ) return;
    setTitleImport();
    new ImportZipTask( this, null, false ) .execute( filename ); // force = true (skip version checks)
  }
 
  /** import survey data from a URI
   * @param uri    input stream uri
   * @param name   file name
   * @param type   file extension (including the dot)
   */
  public void importStream( Uri uri, String name, String type )
  {
    // FIXME connect-title string
    // TDLog.v( "Main import with uri stream <" + name + "> type <" + type + ">" );
    if ( type.equals(".zip") ) {
      // TDToast.makeLong( R.string.import_zip_wait );
      setTitleImport();
      new ImportZipTask( this, uri, false ) .execute( name ); // force = true (skip version checks)
    // } else if ( type.equals(".top") ) {
    //   setTitleImport();
    //   new ImportPocketTopoTask( this, uri ).execute( null, name );  // null filename (use fis); name = surveyname
    // } else {
    //   setTheTitle( );
    }
    // FIXME SYNC updateDisplay();
  }
  
  /** start the import task
   * @param uri     uri of the import file
   * @param name    name of the import file
   * @param type    import format type
   * @param data    import data
   */   
  public void importReader( Uri uri, String name, String type, ImportData data )
  {
    // FIXME connect-title string
    TDLog.v( "Main import with reader <" + name + "> type <" + type + "> + Uri path " +  uri.getPath() );
    ParcelFileDescriptor pfd = TDsafUri.docReadFileDescriptor( uri );
    // InputStreamReader isr = new InputStreamReader( TDsafUri.docFileInputStream( pfd ) );
    if ( type.equals( TDPath.TH ) ) {
      setTitleImport();
      // String filepath = uri.getPath().replace("document/primary:", "/sdcard/" ); // FIXME_IMPORT
      String filepath = uri.getPath().replace("document/primary:", Environment.getExternalStorageDirectory().getPath() + "/" ); // FIXME_IMPORT
      TDLog.v( "Main import File Path " + filepath );
      new ImportTherionTask( this, pfd, data ).execute( name, name, filepath ); // filepath must not be null nor empty
    } else if ( type.equals( TDPath.DAT ) ) {
      setTitleImport();
      new ImportCompassTask( this, pfd, data ).execute( name, name );
      // (new ImportDatDialog( this, this, pfd, name )).show();
    } else if ( type.equals( TDPath.TRO ) || type.equals( TDPath.TROX ) ) {
      setTitleImport();
      // TDLog.v( "Main type " + type + " data.trox " + data.mTrox );
      new ImportVisualTopoTask( this, pfd, data ).execute( name, name );
      // (new ImportTroDialog( this, this, pfd, name )).show();
    } else if ( type.equals( TDPath.SVX ) ) {
      setTitleImport();
      String filepath = uri.getPath().replace("document/primary:", Environment.getExternalStorageDirectory().getPath() + "/" ); // FIXME_IMPORT
      new ImportSurvexTask( this, pfd, data ).execute( name, name, filepath ); // filepath must not be null nor empty
    } else if ( type.equals( TDPath.SRV ) ) {
      setTitleImport();
      new ImportWallsTask( this, pfd ).execute( name ); 
    } else if ( type.equals( TDPath.TRB ) ) {
      setTitleImport();
      new ImportTRobotTask( this, pfd ).execute( name ); 
    // } else if ( type.equals( TDPath.CSN ) ) {
    //   setTitleImport();
    //   new ImportCaveSniperTask( this, pfd ).execute( name ); 
    } else if ( type.equals( TDPath.CSV ) ) {
      setTitleImport();
      if ( data.mCsv == ImportData.CSV_BRIC ) {
        new ImportBricCsvTask( this, pfd ).execute( name ); 
      } else if ( data.mCsv == ImportData.CSV_CAVWAY ) {
        new ImportCavwayCsvTask( this, pfd ).execute( name ); 
      } else { // sould not occur
        TDLog.e( "Main no CSV type specified" );
        // TDToast.makeWarn( R.string.warning_no_csv_type );
      }
    // } else {
    //   setTheTitle( );
    }
    // FIXME SYNC updateDisplay();
  }
  
  // ---------------------------------------------------------------


  private MyHorizontalListView mListView;
  private MyHorizontalButtonView mButtonView1;
  private Button     mMenuImage;
  private ListView   mMenu;
  
  private boolean mWithPalette  = false;
  private boolean mWithPalettes = false;
  // private boolean mWithLogs     = false; // NO_LOGS
  // private boolean mWithBackupsClear = false; // CLEAR_BACKUPS

  // /** react to a change in the configuration
  //  * @param cfg   new configuration
  //  */
  @Override
  public void onConfigurationChanged( Configuration new_cfg )
  {
    super.onConfigurationChanged( new_cfg );
    // TDLog.v("Main config changed");
    TDLocale.resetTheLocale();
  }

  /** set the adapter of the menu pull-down list
   */
  void setMenuAdapter( )
  {
    // TDLog.v("Main set menu adapter");
    Resources res = getResources();
    ArrayAdapter< String > menu_adapter = new ArrayAdapter<String >(mActivity, R.layout.menu );

    mWithPalette  = TDLevel.overNormal;
    mWithPalettes = TDLevel.overExpert && TDSetting.mPalettes; // mWithPalettes ==> mWithPalette
    // mWithLogs     = TDLevel.overAdvanced; // NO_LOGS
    // mWithBackupsClear = TDLevel.overExpert && TDSetting.mBackupsClear; // CLEAR_BACKUPS
    // TDLog.v("Main Window set menu adapter. With palette " + mWithPalette + " With palettes " + mWithPalettes );

    menu_adapter.add( res.getString( menus[0] ) ); // CLOSE
    menu_adapter.add( res.getString( menus[1] ) ); // CWD
    menu_adapter.add( res.getString( menus[2] ) ); // SEARCH FILTER
    if ( mWithPalette ) menu_adapter.add( res.getString( menus[3] ) ); // PALETTE
    // if ( mWithLogs )    menu_adapter.add( res.getString( menus[2] ) ); // NO_LOGS
    // if ( mWithBackupsClear ) menu_adapter.add( res.getString( menus[3] ) ); // CLEAR_BACKUPS
    // if ( TDLevel.overExpert && mApp_mCosurvey ) menu_adapter.add( res.getString( menus[2] ) ); // IF_COSURVEY
    // if ( TDLevel.overExpert )   menu_adapter.add( res.getString( menus[3] ) ); // UPDATES

    if ( TDLevel.overExpert && TDSetting.mBulkExport ) menu_adapter.add( res.getString( menus[4] ) ); // EXPORT
    menu_adapter.add( res.getString( menus[5] ) ); // ABOUT
    menu_adapter.add( res.getString( menus[6] ) ); // SETTINGS
    menu_adapter.add( res.getString( menus[7] ) ); // HELP

    mMenu.setAdapter( menu_adapter );
    mMenu.invalidate();
  }

  /** close the menu pull-down list
   */
  private void closeMenu()
  {
    mMenu.setVisibility( View.GONE );
    onMenu = false;
  }

  /** show the survey search bar, with the keyboard
   */
  private void openSearch()
  {
    mSearchLayout.setVisibility( View.VISIBLE );
    mSearchText.requestFocus();
    InputMethodManager imm = (InputMethodManager) getSystemService( Context.INPUT_METHOD_SERVICE );
    if ( imm != null ) imm.showSoftInput( mSearchText, InputMethodManager.SHOW_IMPLICIT );
    TDandroid.setButtonBackground( mMenuImage, mButtonMenuFilter );
  }

  /** clear the survey search and hide the search bar
   */
  private void closeSearch( boolean clear_search )
  {
    hideKeyboard();
    if ( clear_search ) {
      mSearchText.setText( "" ); // this updates the survey list
    }
    mSearchLayout.setVisibility( View.GONE );
    setButtonMenu();
  }

  private void setButtonMenu()
  {
    TDandroid.setButtonBackground( mMenuImage, ( /* mSearchText != null && */ mSearchText.length() > 0 )?  mButtonMenuFilter : mButtonMenu );
  }

  /** @return true if the search line is open
   */
  private boolean isSearchOpen() { return mSearchLayout.getVisibility() == View.VISIBLE; }

  /** hide the keyboard of the survey search
   */
  private void hideKeyboard()
  {
    InputMethodManager imm = (InputMethodManager) getSystemService( Context.INPUT_METHOD_SERVICE );
    if ( imm != null ) imm.hideSoftInputFromWindow( mSearchText.getWindowToken(), 0 );
    mSearchText.clearFocus();
  }

  /** handle a tap on a menu item
   * @param pos   menu item index
   */
  private void handleMenu( int pos ) 
  {
    closeMenu();
    // TDToast.make(item.toString() );
    int p = 0;
      Intent intent;
      if ( p++ == pos ) { // CLOSE askClose
        TopoDroidAlertDialog.makeAlert( this, getResources(), R.string.ask_close_app,
          new DialogInterface.OnClickListener() {
            @Override public void onClick( DialogInterface dialog, int btn ) { doCloseApp(); }
          }
        );
      } else if ( p++ == pos ) { // DISTOX_CWD
        intent = new Intent( TDInstance.context, com.topodroid.TDX.CWDActivity.class ); // this
        startActivityForResult( intent, TDRequest.REQUEST_CWD );
      } else if ( p++ == pos ) { // SEARCH FILTER
        if ( isSearchOpen() ) {
          closeSearch( false );
        } else {
          openSearch();
        }
      } else if ( mWithPalette && p++ == pos ) { // PALETTE EXTRA SYMBOLS
        // (new SymbolEnableDialog( mActivity )).show();
        (new SymbolReloadDialog( mActivity, mApp, mWithPalettes )).show();
      // } else if ( mWithLogs && p++ == pos ) { // NO_LOGS
      //   intent = new Intent( mActivity, com.topodroid.prefs.TDPrefActivity.class );
      //   intent.putExtra( TDPrefCat.PREF_CATEGORY, TDPrefCat.PREF_CATEGORY_LOG );
      //   startActivity( intent );
      // } else if ( mWithBackupsClear && p++ == pos ) { // CLEAR_BACKUPS
      //   TopoDroidAlertDialog.makeAlert( this, getResources(), R.string.ask_backups_clear,
      //     new DialogInterface.OnClickListener() {
      //       @Override public void onClick( DialogInterface dialog, int btn ) { doBackupsClear(); }
      //     }
      //   );
      // } else if ( TDLevel.overExpert && mApp_mCosurvey && p++ == pos ) {  // IF_COSURVEY
      //   (new ConnectDialog( mActivity, mApp )).show();
      // } else if ( TDLevel.overExpert && p++ == pos ) {  // UPDATES
      //   // (new TDUpdatesDialog( mActivity, mApp )).show();

      } else if ( TDLevel.overExpert && TDSetting.mBulkExport && p++ == pos ) {  // EXPORT
        new SurveysDialog( mActivity, this ).show();
      } else if ( p++ == pos ) { // ABOUT
        (new TopoDroidAbout( mActivity, this, -2 )).show();
      } else if ( p++ == pos ) { // SETTINGS
        TDSetting.resetFlag();
        intent = new Intent( mActivity, com.topodroid.prefs.TDPrefActivity.class );
        // intent.setAction( Intent.ACTION_VIEW ); // SDK-35
        intent.putExtra( TDPrefCat.PREF_CATEGORY, TDPrefCat.PREF_CATEGORY_ALL );
        startActivityForResult( intent, TDRequest.REQUEST_SETTINGS );
      } else if ( p++ == pos ) { // HELP
        new HelpDialog(mActivity, mActivity, izons, menus, help_icons, help_menus, mNrButton1, help_menus.length, getResources().getString( HELP_PAGE )).show();
      }
    // }
    // updateDisplay();
  }

  void resetUiVisibility()
  {
    getWindow().getDecorView().setSystemUiVisibility( TDSetting.mUiVisibility );
  }

  @Override
  public void onCreate(Bundle savedInstanceState)
  {
    super.onCreate( savedInstanceState );
    // TDLog.v("Main on Create");

    // androidx.core.view.WindowCompat.setDecorFitsSystemWindows( getWindow(), false );
    // getWindpw().setStatusBarColor( Color.TRANSPARENT );

    getWindow().getDecorView().setSystemUiVisibility( TDSetting.mUiVisibility );
    // getWindow().addFlags( android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS );

    TDandroid.setScreenOrientation( this );

    // TDLog.Profile("Main on create);
    setContentView(R.layout.topodroid_activity);
	// setContent( R.layout.topodroid_activity ); // if MyActivity
    mApp = (TopoDroidApp) getApplication();
    mActivity = this;
    TopoDroidApp.mMainActivity = this;
    // mApp_mCosurvey   = TopoDroidApp.mCosurvey; // IF_COSURVEY

    // mArrayAdapter = new ArrayAdapter<>( this, R.layout.message );
    mArrayAdapter = new ListItemAdapter( this, R.layout.message );

    // mTdLayout = (LinearLayout) findViewById( R.id.td_layout );
    // mRelLayout = (RelativeLayout) findViewById( R.id.rel_layout );

    ListView list = (ListView) findViewById(R.id.td_list);
    list.setAdapter( mArrayAdapter );
    list.setOnItemClickListener( this );
    list.setLongClickable( true );
    list.setOnItemLongClickListener( this );
    list.setDividerHeight( 2 );

    mSearchLayout = (LinearLayout) findViewById( R.id.search_layout );
    mSearchText   = (EditText) findViewById( R.id.search_text );
    mSearchText.addTextChangedListener( new TextWatcher() {
      @Override public void beforeTextChanged( CharSequence cs, int start, int count, int after ) { }
      @Override public void onTextChanged( CharSequence cs, int start, int before, int count ) { }
      @Override public void afterTextChanged( Editable e ) {
        mSurveyFilter.setText( e.toString() );
        updateDisplay();
        if ( ! mSurveyFilter.isEmpty() ) ((ListView) findViewById( R.id.td_list )).setSelection( 0 ); // best matches first
      }
    } );
    mSearchText.setOnEditorActionListener( new TextView.OnEditorActionListener() {
      @Override public boolean onEditorAction( TextView v, int action, KeyEvent event ) {
        hideKeyboard();
        return true;
      }
    } );
    ((Button) findViewById( R.id.search_clear )).setOnClickListener( new View.OnClickListener() {
      @Override public void onClick( View v ) {
        if ( mSearchText.getText().length() > 0 ) {
          mSearchText.setText( "" );
        } else {
          closeSearch( true );
        }
      }
    } );

    // TDLog.Profile("Main menu");
    mMenuImage = (Button) findViewById( R.id.handle );
    mMenuImage.setOnClickListener( this );
    mMenu = (ListView) findViewById( R.id.menu );
    mMenu.setOnItemClickListener( this );
    // setMenuAdapter( ); // in on Start()
    // closeMenu();

    // // HOWTO adjust size programmatically
    // 
    // String lang = Locale.getDefault().language;
    // int widthDp = 150;
    // if ( lang.equals("de") ) { widthDp = 200; }
    // // else if ( ... )
    // int pxl = (int)( widthDp * getResources().getSystem().getDisplayMetrics().density );
    // LayoutParam params = mMenu.getLayoutarams();
    // params.width = pxl;
    // // params.weight = ...
    // mMenu.setLayoutParams( params );

    // TDLog.Profile("Main buttons");
    mListView = (MyHorizontalListView) findViewById(R.id.listview);
    mListView.setEmptyPlaceholder( true );

    // if ( ! TDandroid.canRun( this, this ) ) {
    //   // TDLog.v("Main PERM " + "cannot run");
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), "Required Permissions not granted", 
    //     new DialogInterface.OnClickListener() {
    //       @Override
    //       public void onClick( DialogInterface dialog, int btn ) { 
    //         // TDLog.v("Main PERM " + "create perms");
    //         ++ mRequestPermissionTime;
    //         TDandroid.createPermissions( mApp, mActivity, mRequestPermissionTime );
    //       }
    //     } );
    // } 

    // mApp_mCheckPerms = TopoDroidApp.mCheckPerms;

    // TDLog.v("Main VERSION " + TDVersion.string() );

    // The following is good to get permission to the document-tree
    // which does not present a File API to the files
    // For example /sdcard/Documents is 
    //     content://com.android.externalstorage.documents/tree/primary%3ADocuments
    // 
    // if ( ! TDInstance.hasFolderPermission() ) {
    //   // TDLog.v("Main no folder permission ");
    //   // TDLog.v("Main request TREE URI");
    //   Intent intent = new Intent( Intent.ACTION_OPEN_DOCUMENT_TREE );
    //   intent.addFlags( Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
    //                  | Intent.FLAG_GRANT_WRITE_URI_PERMISSION 
    //                  | Intent.FLAG_GRANT_READ_URI_PERMISSION );
    //   startActivityForResult( intent, TDRequest.REQUEST_TREE_URI );
    // }

    final View contentView = findViewById( R.id.td_layout );

    getWindow().getDecorView().setOnApplyWindowInsetsListener(
      new View.OnApplyWindowInsetsListener()
      {
        @Override 
        public android.view.WindowInsets onApplyWindowInsets( View v, android.view.WindowInsets insets )
        {
          contentView.setPadding( contentView.getPaddingLeft(), 
                                  0, // insets.getSystemWindowInsetTop(), 
                                  contentView.getPaddingRight(),
                                  0 // contentView.getPaddingBottom()
                                );
          return insets;
          // toolbar.getLayoutParams().height = 
          //   v.getContext().getTheme().obtainStyledAttributes( new int[] { android.R.attr.actionBarSize } )
          //    .getDimensionPixelSize( 0, 0 ) + insets.getSystemWindowInsetTop();
          // return insets.consumeSystemWindowInsets();
        }
      } );

  }

  static private boolean done_init_dialogs = false;

  /** display the init dialogs
   * @note called also by DialogR
   */
  void showInitDialogs( ) // PRIVATE_STORAGE dropped arg say_dialog_r effectively unused
  {
    TDLog.v( "Main INIT dialogs - already done: " + done_init_dialogs /* + " say_dialog_r " + say_dialog_r */ );
    // if ( TDandroid.PRIVATE_STORAGE && TopoDroidApp.sayDialogR() ) { // FIXME_R : PRIVATE_STORAGE = false
    //   TDLog.v( "Main Dialog R: delaying init environment second");
    //   (new DialogR( this, this)).show();
    //   // TopoDroidApp.setSayDialogR( false );
    //   return;
    // } 
    if ( done_init_dialogs ) return;
    String app_dir = TDInstance.context.getExternalFilesDir( null ).getPath();
    // TDLog.v( "Main INIT dialogs: app_dir <" + app_dir + ">" );
    done_init_dialogs = true;
    // TDLog.v( "Main INIT environment second");
    // boolean ok_folder = 
    TopoDroidApp.initEnvironmentSecond( );

    // TDLog.v( "Main INIT environment second done " + ok_folder );
    // if ( TDVersion.targetSdk() > 29 ) { // FIXME_TARGET_29
    //   // TDLog.v( "Main init environment target " + TDVersion.targetSdk() );
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), ( ok_folder ? R.string.target_sdk : R.string.target_sdk_stale ),
    //     new DialogInterface.OnClickListener() {
    //       @Override public void onClick( DialogInterface dialog, int btn ) { finish(); }
    //     }
    //   );
    // } else 
    // if ( ! ok_folder ) {
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), getResources().getString(R.string.tdx_stale), R.string.button_ok,
    //     -1, // R.string.button_help,
    //     new DialogInterface.OnClickListener() {
    //       @Override public void onClick( DialogInterface dialog, int btn ) { finish(); }
    //     }, 
    //     null
    //     // new DialogInterface.OnClickListener() {
    //     //   @Override public void onClick( DialogInterface dialog, int btn ) {
    //     //     new WebView
    //     //   }
    //     // }
    //   );
    // }

    // TDLog.v( "Main INIT welcome screen");
    if ( mApp.mWelcomeScreen ) {
      TopoDroidApp.setBooleanPreference( "DISTOX_WELCOME_SCREEN", false );
      mApp.mWelcomeScreen = false;
      if ( mApp.mSetupScreen ) {
        TopoDroidApp.setBooleanPreference( "DISTOX_SETUP_SCREEN", false );
        mApp.mSetupScreen = false;
        doNextSetup( SETUP_WELCOME );
      } else {
        (new TopoDroidAbout( this, this, -2 )).show();
        // TopoDroidAbout tda = new TopoDroidAbout( this, this, -2 );
        // tda.setOnCancelListener( this );
        // tda.setOnDismissListener( this );
        // tda.show();
      }
    } else if ( mApp.isUpdate ) {
      (new TopoDroidAbout( this, this, -2 )).show();
    }
    
    // TDLog.v( "Main INIT symbols");
    // FIXME INSTALL_SYMBOL
    // if ( mApp.askSymbolUpdate ) {
    //   // (new TopoDroidVersionDialog(this, mApp)).show();
    //   // FIXME SYMBOL if symbol have not been updated TopoDroid exits
    //   // if ( mApp.askSymbolUpdate ) finish();
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), R.string.version_ask,
    //     new DialogInterface.OnClickListener() {
    //       @Override
    //       public void onClick( DialogInterface dialog, int btn ) {
    //         mApp.installSymbols( true );
    //       }
    //   } );
    // }
    // // mApp.installSymbols( true );

    // setTitleColor( TDColor.TITLE_NORMAL );

    // new AsyncTask<Void,Void,Void>() {
    //   @Override
    //   protected Void doInBackground(Void... arg0) 
    //   { 
    //     BrushManager.doMakePaths( );
    //     WorldMagneticModel.loadEGM9615( mApp );
    //     // int n_terms = MagUtil.CALCULATE_NUMTERMS( 12 );
    //     // WorldMagneticModel.loadWMM( mApp, n_terms );
    //     return null;
    //   }
    // };
    // TDLog.Profile("Main thread");
    // if ( mApp_mCheckPerms >= 0 )
    {
      Thread loader = new Thread() {
        @Override
        public void run() {
          TDLog.v("MAIN: app start-up step 2");
          mApp.startupStep2();
          WorldMagneticModel.loadEGM9615( mApp );
        }
      };
      loader.setPriority( Thread.MIN_PRIORITY );
      loader.start();
    }
    setTheTitle();

    // TDLog.v( "Main INIT check intent");
    Intent intent = getIntent();
    if ( intent != null ) {
      Bundle extras = intent.getExtras();
      if ( extras != null ) {
        String action = intent.getExtras().getString("action");
        if ( action != null ) {
          // TDLog.v("Main SHORT action " + action);
          if ( action.equals("new_survey") ) {
            startSurveyDialog( );
          } else if ( action.equals("distox") ) {
            startDistoXActivity();
          }
        }
      }
    }
  }

  // /** delete tdr backup files --> CLEAR_BACKUPS MOVE TO SurveyWindow
  //  */
  // private void doBackupsClear()
  // {
  //   Thread cleaner = new Thread() {
  //     @Override
  //     public void run() { 
  //       File dir = TDPath.getTdrDir();
  //       // TDLog.v( "Main clear tdr backups from " + dir.getPath() );
  //       File[] files = dir.listFiles( new FileFilter() { 
  //         public boolean accept( File f ) { 
  //             return f.getName().matches( ".*tdr.bck.?" );
  //         }
  //       } );
  //       if ( files != null ) {
  //         for (File f : files) {
  //           TDFile.deleteFile( f );
  //         }
  //       }
  //     }
  //   };
  //   // cleaner.setPriority( Thread.MIN_PRIORITY );
  //   cleaner.start();
  // }

  private int mNrButton1 = 5;

  void resetButtonBar()
  {
    int size = TopoDroidApp.setListViewHeight( getApplicationContext(), mListView );
    TDLog.v("Main reset button cache. Size " + size );
    MyButton.resetButtonCache( size );

    // TDToast.make( "SIZE " + size );
    Resources res = getResources();

    // FIXME THMANAGER
    mNrButton1 = 4;
    if ( TDLevel.overNormal ) {
      ++mNrButton1; // CAVE3D
      if ( TDLevel.overExpert ) {
        ++ mNrButton1; // TH MANAGER
        if ( TDSetting.mTh2Edit ) ++ mNrButton1; // TH2EDIT DRAWING
      }
    }
    mButton1 = new Button[ mNrButton1 + 1 ];

    mButtonMenu = MyButton.getButtonBackground( this, res, R.drawable.iz_menu );
    mButtonMenuFilter = MyButton.getButtonBackground( this, res, R.drawable.iz_menu_filter );
    // setButtonMenu(); // 20261218 done by itself
    for (int k=0; k < mNrButton1; ++k ) {
      mButton1[k] = MyButton.getButton( mActivity, this, izons[k] );
      // mButton1[k].setElevation(40);
    }
    mButton1[mNrButton1] = MyButton.getButton( mActivity, null, R.drawable.iz_empty );

    mButtonView1 = new MyHorizontalButtonView( mButton1 );
    mListView.setAdapter( mButtonView1.mAdapter );

    mButtonDistoX0 = MyButton.getButtonBackground( this, res, R.drawable.iz_disto0b );
    mButtonDistoX1 = MyButton.getButtonBackground( this, res, R.drawable.iz_disto1b );
    mButtonDistoX2 = MyButton.getButtonBackground( this, res, R.drawable.iz_disto2b );
    mButtonDistoX3 = MyButton.getButtonBackground( this, res, R.drawable.iz_disto3b );
    mButtonSap5    = MyButton.getButtonBackground( this, res, R.drawable.iz_sap5 );
    mButtonSap6    = MyButton.getButtonBackground( this, res, R.drawable.iz_sap6 );
    mButtonBric4   = MyButton.getButtonBackground( this, res, R.drawable.iz_bric );
    // mButtonBric5   = mButtonBric4; // MyButton.getButtonBackground( this, res, R.drawable.iz_bric );
    mButtonCavwayX1 = MyButton.getButtonBackground( this, res, R.drawable.iz_cavwayx1 );
    mButtonDiscoX   = MyButton.getButtonBackground( this, res, R.drawable.iz_discox );
    mButtonJedeye   = MyButton.getButtonBackground( this, res, R.drawable.iz_jedeye );

    // mButton1[2].setOnLongClickListener( this ); // IMPORT ZIP
    setButtonDevice();
    // mRelLayout.invalidate();
  }

  /** set the icon of the "device" button
   */
  public void setButtonDevice()
  {
    if ( TDInstance.isDeviceX310() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonDistoX2 );
    } else if ( TDInstance.isDeviceXBLE() ) { 
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonDistoX3 );
    } else if ( TDInstance.isDeviceA3() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonDistoX1 );
    } else if ( TDInstance.isDeviceBric() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonBric4 );
    // } else if ( TDInstance.isDeviceBric5() ) {
    //   TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonBric5 );
    } else if ( TDInstance.isDeviceSap5() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonSap5 );
    } else if ( TDInstance.isDeviceSap6() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonSap6 );
    } else if ( TDInstance.isDeviceCavwayX1() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonCavwayX1 );
    } else if ( TDInstance.isDeviceDiscoX() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonDiscoX );
    } else if ( TDInstance.isDeviceJedeye() ) {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonJedeye );
    } else {
      TDandroid.setButtonBackground( mButton1[BTN_DEVICE], mButtonDistoX0 );
    }
  }
    

  @Override
  public void onDismiss( DialogInterface d )
  { 
    if ( d == (Dialog)mTopoDroidAbout ) {
      if ( ! mApp.isUpdate ) doNextSetup( mTopoDroidAbout.nextSetup() );
      mTopoDroidAbout = null;
    }
  }

  @Override
  public void onCancel( DialogInterface d )
  {
    if ( d == (Dialog)mTopoDroidAbout ) {
      if ( ! mApp.isUpdate ) doNextSetup( mTopoDroidAbout.nextSetup() );
      mTopoDroidAbout = null;
    }
  }

  // private void restoreInstanceState(Bundle map )
  // {
  // }

  // private void restoreInstanceFromData()
  // { 
  // }
    
  // private void saveInstanceToData()
  // {
  // }

  // @Override
  // public void onSaveInstanceState(Bundle outState) 
  // {
  // }

  // ------------------------------------------------------------------
  // LIFECYCLE
  //
  // onCreate --> onStart --> onResume
  //          --> onSaveInstanceState --> onPause --> onStop | drawing | --> onStart --> onResume
  //          --> onSaveInstanceState --> onPause [ off/on ] --> onResume
  //          --> onPause --> onStop --> onDestroy

  Intent mZipIntent = null; // ACTION_VIEW for zip intent

  @Override
  public void onStart()
  {
    super.onStart();
    TDLog.v( "Main on Start " );
    // restoreInstanceFromFile();
    // TDLog.v( "Main on Start: check BT " + do_check_bt + " enabled " + DeviceUtil.isAdapterEnabled() );
    if ( ! TDandroid.canManageExternalStorage( this ) ) {
      // TDLog.v("Main cannot manage external storage");
      TDandroid.requestExternalStorage( this, this );
    }

    // TDLog.Profile("Main Window on Start");
    if ( do_check_bt ) {
      do_check_bt = false;
      if ( DeviceUtil.hasAdapter() ) {
        if ( TDSetting.mCheckBT == 1 && ! DeviceUtil.isAdapterEnabled() ) {    
          if ( TDandroid.BELOW_API_31 ) {
            try {
              Intent enableIntent = new Intent(DeviceUtil.ACTION_REQUEST_ENABLE);
              // enableIntent.setAction( Intent.ACTION_DEFAULT ); // SDK-35
              startActivityForResult(enableIntent, TDRequest.REQUEST_ENABLE_BT);
            } catch ( SecurityException e ) {
              // TDLog.e("Main SECURITY request bluetooth " + e.getMessage() );
              TDToast.makeBad("Security error: request bluetooth");
            }
          } else {
            TDToast.makeBad( R.string.no_bt );
          }
        // } else {
          // nothing to do: scanBTDevices(); is called by menu CONNECT
        }
        // FIXME_BT
        // setBTMenus( DeviceUtil.isAdapterEnabled() );
      } else {
        TDToast.makeBad( R.string.no_bt );
      }
    }
    // mApp.checkAutoPairing(); // already done when prefs are loaded

    // THIS IS COMMENTED BECAUSE I'M NOT SURE IT IS A GOOD THING
    // if ( ! TDLevel.mDeveloper ) new TDVersionDownload( this ).execute(); 

    // if ( ! TDandroid.canManageExternalStorage( this ) ) {
    //   // TDLog.v("Main cannot manage external storage");
    //   (new DialogR( this, this)).show(); // FIXME_R
    // } else
    {
      // the database is opened after the second step of envs initialization
      // TDLog.v("Main can manage external storage - has db " + TopoDroidApp.hasTopoDroidDatabase() );
      // int perms = TDandroid.createPermissions( mApp, mActivity, mRequestPermissionTime );

      if ( TDandroid.canRun( mApp, mActivity ) && ! TDandroid.PRIVATE_STORAGE ) {
        // TDLog.v("Main can run - has db " + TopoDroidApp.hasTopoDroidDatabase() + " init envs first [1]");
        mApp.initEnvironmentFirst( );
        // TDLog.v("Main show init dialogs [1]");
        showInitDialogs( );
      } else {
        // if ( TDandroid.PRIVATE_STORAGE && ! TopoDroidApp.hasTopoDroidDatabase() ) TopoDroidApp.setSayDialogR( true );
        // TDLog.v("Main: has db " + TopoDroidApp.hasTopoDroidDatabase() + " request perms time " + mRequestPermissionTime );
        if ( TDandroid.createPermissions( mApp, mActivity, mRequestPermissionTime ) == 0 ) {
          // TDLog.v("Main can run - init envs first [2]");
          mApp.initEnvironmentFirst( );
          // TDLog.v("Main show init dialogs [2]");
          showInitDialogs( );
        // } else {  // the followings are delayed after the permissions have been granted
        //   mApp.initEnvironmentFirst( );
        //   if ( perms == 0 ) showInitDialogs( ); // this had arg "say_dialog_r = ! TopoDroidApp.hasTopoDroidDatabase()"
        }
      }
    }

    TDLocale.resetTheLocale();
    resetButtonBar(); // 6.0.33
    setMenuAdapter( );
    closeMenu();

    Intent intent = getIntent();
    if ( intent != null ) {
      String action = intent.getAction();
      if ( action != null ) {
        // this code is for the action "TopoDroid.intent.action.Import"
        if ( action.equals("TopoDroid.intent.action.Import") ) {
          // boolean ok = false;
          Bundle extras = getIntent().getExtras();  
          if ( extras != null ) {
            String request  = extras.getString( "REQUEST" );
            if ( request != null && request.equals("unarchive") ) {
              Uri data = intent.getData();
              if ( data != null ) {
                mZipIntent = intent;
                // ok = true;
              }
            }
          }
          // if ( ! ok ) {
          //   // setResult( RESULT_CANCELED, new Intent() );
          //   finish();
          // }
        }
        // this code is for the action "android.intent.action.VIEW"
        // else if ( action.equals("android.intent.action.VIEW") ) {
        //   Uri data = intent.getData();
        //   if ( data != null ) {
        //     mZipIntent = intent;
        //     TDLog.v("Main got intent " + action + " - mZipPath " + data.getPath() );
        //   } else {
        //     TDLog.v("Main got intent " + action + " - null data");
        //   }
        // }
      }
    }
    if ( TDSetting.mDivingMode ) TopoDroidApp.updateAnalytic( TDAnalytics.DIVING );
    if ( TDSetting.mBlunderShot ) TopoDroidApp.updateAnalytic( TDAnalytics.BLUNDER );
    if ( TDSetting.mKeyboard ) TopoDroidApp.updateAnalytic( TDAnalytics.KEYBOARD );
    TopoDroidApp.checkAnalytics( this );
  }


  @Override
  public synchronized void onResume() 
  {
    super.onResume();
    TDLog.v( "Main on Resume " );
    setButtonMenu();

    // TODO OPEN DATABASE HERE
    boolean ok_folder = TopoDroidApp.initEnvironmentThird();

    // FIXME_CT
    TopoDroidApp.checkCT( this );

    // if ( TDVersion.targetSdk() > 29 ) { // FIXME_TARGET_29
    //   // TDLog.v( "Main init environment target " + TDVersion.targetSdk() );
    //   TopoDroidAlertDialog.makeAlert( this, getResources(), ( ok_folder ? R.string.target_sdk : R.string.target_sdk_stale ),
    //     new DialogInterface.OnClickListener() {
    //       @Override public void onClick( DialogInterface dialog, int btn ) { finish(); }
    //     }
    //   );
    // } else 

    if ( ! ok_folder && ! TDandroid.PRIVATE_STORAGE && mRequestPermissionTime > 0 ) {
      TopoDroidAlertDialog.makeAlert( this, getResources(), getResources().getString(R.string.tdx_stale), R.string.button_ok,
        -1, // R.string.button_help,
        new DialogInterface.OnClickListener() {
          @Override public void onClick( DialogInterface dialog, int btn ) { finish(); }
        }, 
        null
      );
      return;
    } 
    // FIXME added three calls - but they should not be necessary ...
    mListView.invalidate();
    mMenuImage.invalidate();
    updateDisplay( ); // this was already done
    ((ListView) findViewById(R.id.td_list)).invalidate();

    mApp.resumeComm();

    // restoreInstanceFromFile();

    // This is necessary: switching display off/on there is the call sequence
    //    [off] onSaveInstanceState
    //    [on]  onResume
    if ( TopoDroidApp.mCheckManualTranslation ) {
      TopoDroidApp.mCheckManualTranslation = false;
      checkManualTranslation();
    }

    if ( mZipIntent != null && ok_folder ) { // the import needs the database: without it the request is kept for a later resume
      setIntent( new Intent( Intent.ACTION_MAIN ) ); // the import request is served once: onStart reads the activity intent every time
      String filename = importFile( mZipIntent );
      mZipIntent = null;
      if ( filename != null ) {
        updateDisplay();
        TDToast.make( String.format( getResources().getString( R.string.imported_file ), filename ) );
      }
    }

  }

  @Override
  protected synchronized void onPause() 
  { 
    super.onPause();
    TDLog.v("Main on Pause");
    mApp.suspendComm();
    if ( mSearchLayout.getVisibility() == View.VISIBLE ) hideKeyboard(); // keep the search, but not the keyboard
  }

  @Override
  public void onStop()
  {
    super.onStop();
    TDLog.v("Main on Stop");
    // if ( TopoDroidApp.isTracing ) {
    //   Debug.stopMethodTracing();
    // }
  }

  @Override
  public synchronized void onDestroy() 
  {
    super.onDestroy();
    if ( doubleBackHandler != null ) {
      doubleBackHandler.removeCallbacks( doubleBackRunnable );
    }
    TDLog.v( "Main on Destroy " );
    // FIXME if ( mApp.mComm != null ) { mApp.mComm.interrupt(); }
    // FIXME BT_RECEIVER mApp.resetCommBTReceiver();
    // saveInstanceToData();

    mApp.stopPairingRequest(); // FIXME DROP_PAIRING
    // if ( TopoDroidApp.sayDialogR() ) { // FIXME_R PRIVATE_STORAGE = false
    //   android.os.Process.killProcess( android.os.Process.myPid() );
    // }
  }

  private boolean doubleBack = false;
  private Handler doubleBackHandler = new Handler();
  private Toast   doubleBackToast = null;

  private final Runnable doubleBackRunnable = new Runnable() {
    @Override 
    public void run() {
      doubleBack = false;
      if ( doubleBackToast != null ) doubleBackToast.cancel();
      doubleBackToast = null;
    }
  };

  /** handle the HW back-key press
   */
  @Override
  public void onBackPressed () // askClose
  {
    // TDLog.v( "Main on back pressed" );
    if ( onMenu ) {
      closeMenu();
      return;
    }
    if ( mSearchLayout.getVisibility() == View.VISIBLE ) {
      closeSearch( false );
      return;
    }
    if ( TDSetting.mSingleBack ) {
      super.onBackPressed(); // FIXME issue 167
    } else if ( doubleBack ) {
      if ( doubleBackToast != null ) doubleBackToast.cancel();
      doubleBackToast = null;
      super.onBackPressed(); // FIXME issue 167
    } else {
      doubleBack = true;
      doubleBackToast = TDToast.makeToast( R.string.double_back );
      doubleBackHandler.postDelayed( doubleBackRunnable, 1000 );
    }
  }

  public void doCloseApp()
  {
    super.onBackPressed(); // FIXME issue 167
  }

  // ------------------------------------------------------------------
 
  /** attach base context
   * @param ctx   context
   */
  @Override
  protected void attachBaseContext( Context ctx )
  {
    // TDLog.v("Main attach base context");
    TDInstance.context = ctx;
    TDLocale.resetTheLocale( );
    super.attachBaseContext( TDInstance.context );
  }

  /** handle the result of an activity request
   * @param request   request code
   * @param result    result code
   * @param intent    result intent
   */
  public void onActivityResult( int request, int result, Intent intent ) 
  {
    // TDLog.v( "Main on Activity Result " + request + " " + result );
    Bundle extras = (intent != null )? intent.getExtras() : null;
    switch ( request ) {
      case TDRequest.REQUEST_CWD:
        if ( result == RESULT_OK && extras != null ) {
          String cwd = extras.getString( TDTag.TOPODROID_CWD );
          TDLog.v("Main got CWD <" + cwd + ">" );
          if ( ! TDString.isNullOrEmpty( cwd ) ) {
            TopoDroidApp.setCWDPreference( CWDfolder.folderName( cwd ) );
          }
        } else if ( result == RESULT_CANCELED ) {
	  TDLog.e("Main could not set CWD");
	}
        break;
      case TDRequest.REQUEST_ENABLE_BT:
        // TDLocale.resetTheLocale(); // OK-LOCALE apparently this does not affect locale
        if ( result == Activity.RESULT_OK ) {
          // nothing to do: scanBTDevices() is called by menu CONNECT
        } else if ( /* ! TopoDroidApp.sayDialogR() && */ say_BT_not_enabled ) { // FIXME_R PRIVATE_STORAGE = false
          say_BT_not_enabled = false;
          TDToast.makeBad(R.string.not_enabled );
          // finish();
        }
        // FIXME_BT
        // FIXME mApp.mBluetooth = ( result == Activity.RESULT_OK );
        // setBTMenus( DeviceUtil.isAdapterEnabled() );
        updateDisplay( );
        break;
      case TDRequest.REQUEST_SETTINGS:
        if ( result == Activity.RESULT_OK ) {
          if ( TDSetting.isFlagMenu() ) {
            // TDLog.v("Main setting activity result: menu flag");
            setMenuAdapter( );
          }
        } else {
          TDLog.e("Main SETTINGS canceled");
        }
        break;
      case TDRequest.REQUEST_GET_IMPORT: // handle a survey/zip import 
        if ( result == Activity.RESULT_OK ) {
          if ( mImportData.mType == TDConst.FOLDER ) {
            importFolder( intent );
          } else { 
            importFile( intent );
          }
        } else {
          TDLog.e("Main IMPORT canceled");
        }
        break;
    }
  }

  private void importFolder( Intent intent )
  {
    Uri uri = intent.getData();   // import uri - may NullPointerException
    // final take_flag = intent.getFlags() & ( Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION );
    final int take_flag = intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION ;
    ContentResolver cr = this.getContentResolver();
    cr.takePersistableUriPermission( uri, take_flag );
    String dirname = TDsafUri.getDocumentName( uri ); // uri.getLastPathSegment();
    TDLog.v("Main import folder <" + dirname + ">");
    String dir_id = DocumentsContract.getTreeDocumentId( uri );
    Uri child = DocumentsContract.buildChildDocumentsUriUsingTree( uri, dir_id );
    String[] projection = new String[] {
      DocumentsContract.Document.COLUMN_DISPLAY_NAME, 
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_DOCUMENT_ID
    };
    int cnt = 0;
    try ( Cursor cursor = cr.query( child, projection, null, null, null) ) {
      if ( cursor != null ) {
        while ( cursor.moveToNext() ) {
          String name = cursor.getString( 0 );
          String mime = cursor.getString( 1 );
          String id   = cursor.getString( 2 );
          boolean is_zip = "application/zip".equalsIgnoreCase( mime ) || "application/x-zip-compressed".equalsIgnoreCase( mime ); 
          boolean is_ext = name != null && name.toLowerCase().endsWith( ".zip" );
          if ( is_zip && is_ext ) {
            Uri file = DocumentsContract.buildDocumentUriUsingTree( uri, id );
            TDLog.v("Main ZIP <" + id + ">" );
            if ( importOneZip( file, false ) ) ++cnt;
          }
        }
      }
    } catch ( Exception e ) { 
      // TODO
    }
    String result = getResources().getQuantityString( R.plurals.surveys_import, cnt, cnt );
    TDToast.make( result );
  }

  /** IMPORT: import data from a file
   * @param intent   import intent
   * @return filename or null if fail
   */
  private String importFile( Intent intent )
  {
    Uri uri = intent.getData();   // import uri - may NullPointerException
    String mimetype = TDsafUri.getDocumentType( uri );
    String filename = TDsafUri.getDocumentName( uri ); // import filename [muddymohawk begin]
    StringPair name_ext = TDio.getNameAndExtension( filename );
    String name = name_ext.getFirst();
    String ext  = name_ext.getSecond();
    if ( name != null ) { // if ( filename != null ) 
      // // TDLog.v( "Main import: uri " + uri.toString() + " mime " + mimetype + " filename <" + filename + ">" );
      // int ros = filename.indexOf(":"); // drop the "content" header
      // if ( ros >= 0 ) filename = filename.substring( ros+1 ); 
      // int slash = filename.lastIndexOf("/");
      // if ( slash >= 0 ) filename = filename.substring( slash + 1 );
      // int pos   = filename.lastIndexOf("."); 
      // String ext  = (pos >= 0 )? filename.substring( pos ).toLowerCase( Locale.getDefault() ) : ""; // extension with leading '.'
      // String name = TDString.spacesToUnderscore( (pos > 0 )? filename.substring( 0, pos ) : filename ); // [muddymohawk end]
      TDLog.v( "Main import URI: filename " + filename + " mime " + mimetype + " name <" + name + "> ext <" + ext + ">" );
      if ( "application/zip".equals( mimetype ) ) {
        importOneZip( uri, true );
        return null;
      } else {
        // TDLog.v( "Main import non-zip: ext " + ext + " mime " + mimetype );
        String type = TDPath.checkImportTypeStream( ext );
        if ( type != null ) {
          TDLog.v( "Main import stream: type " + type + " name " + name );
          importStream( uri, name, type );
        } else {
          type = TDPath.checkImportTypeReader( ext );
          if ( type != null ) {
            TDLog.v( "Main import reader: type " + type + " file " + filename );
            importReader( uri, name, type, mImportData );
          } else {
            TDLog.e("Main import reader: unsupported type NULL - file " + filename + " ext " + ext );
            TDToast.makeBad( String.format( getResources().getString( R.string.unsupported_extension ), ext ) );
            return null;
          }
        }
      }
    }
    return filename;
  }

  /** import one zip file
   * @param uri   zip uri
   * @param toast wheter to toast
   * @return true if success
   */
  private boolean importOneZip( Uri uri, boolean toast )
  {
    boolean ret = false;
    ParcelFileDescriptor pfd = TDsafUri.docReadFileDescriptor( uri );
    FileInputStream fis = TDsafUri.docFileInputStream( pfd );
    // if ( fis.markSupported() ) fis.mark();
    ManifestInfo info = new ManifestInfo();
    Archiver.getOkManifest( mApp, fis, info );
    try { fis.close(); } catch ( IOException e ) {
      TDLog.e( "Main 1-zip close " + e.getMessage() );
      return false;
    }
    TDsafUri.closeFileDescriptor( pfd );

    int manifest_ok = info.error;
    if ( manifest_ok >= 0 ) {
      ParcelFileDescriptor pfd2 = TDsafUri.docReadFileDescriptor( uri );
      FileInputStream fis2 = TDsafUri.docFileInputStream( pfd2 );
      int err = Archiver.unArchive( mApp, fis2, info ); 
      try { 
        fis2.close();
        ret = true;
      } catch ( IOException e ) {
        TDLog.e( "Main 1-zip close-2 " + e.getMessage() );
      }
      TDsafUri.closeFileDescriptor( pfd2 );

      if ( err > 0 && toast ) { // Archiver.ERR_OK_WITH_COLOR_RESET
        TDToast.makeWarn( R.string.archive_reset_color );
      }
      return ret;
    } else {
      TDLog.e( "Main 1-zip manifest " + manifest_ok );
      int bad = -1;
      switch ( -manifest_ok ) {
        case  1: bad = R.string.bad_manifest_zip;      break;
        case  2: bad = R.string.bad_manifest_td;       break;
        case  3: bad = R.string.bad_manifest_db_old;   break;
        case  4: bad = R.string.bad_manifest_db_new;   break;
        // case  5: bad = R.string.bad_manifest_name;     break;
        case  6: bad = R.string.bad_manifest_present;  break;
        case  7: bad = R.string.bad_manifest_db;       break;
        case  8: bad = R.string.bad_manifest_sql;      break;
        case  9: bad = R.string.bad_manifest_number;   break;
        case 10: bad = R.string.bad_manifest_manifest; break;
        case 11: bad = R.string.bad_manifest_file;     break;
        case 12: bad = R.string.bad_manifest_error;    break;
        case 13: bad = R.string.bad_manifest_missing;  break;
        case 14: bad = R.string.bad_manifest_other;    break;
        default:
          if ( toast ) TDToast.makeBad( String.format( getResources().getString( R.string.bad_manifest ), (-manifest_ok) ) );
      }
      if ( bad > 0 && toast ) {
        TDToast.makeBad( bad );
      }
      return false;
    }
  }

  /** handle a HW key press
   * @param code   key code
   * @param event  key event
   * @return true if the key-press has been handled
   */
  @Override
  public boolean onKeyDown( int code, KeyEvent event )
  {
    switch ( code ) {
      case KeyEvent.KEYCODE_BACK: // HARDWARE BACK (4)
        onBackPressed();
        return true;
      case KeyEvent.KEYCODE_MENU:   // HARDWARE MENU (82)
        UserManualActivity.showHelpPage( mActivity, getResources().getString( HELP_PAGE ));
        return true;
      // case KeyEvent.KEYCODE_VOLUME_UP:   // (24)
      // case KeyEvent.KEYCODE_VOLUME_DOWN: // (25)
      default:
        // TDLog.e( "Main key down: code " + code );
    }
    return false;
  }

  /* FIXME-23 */
  // this is called only for androidx.appcompat.app.AppCompatActivity so it is pretty useless
  // it is called on Android-11 API-30
  @Override
  public void onRequestPermissionsResult( int code, final String[] perms, int[] results )
  {
    // TDLog.v(  "Main perm request result " + results.length + " request time " + mRequestPermissionTime );
    ++ mRequestPermissionTime;
    if ( code == TDRequest.REQUEST_PERMISSIONS ) {
      if ( results.length > 0 ) {
        int granted = 0;
	for ( int k = 0; k < results.length; ++ k ) {
	  TDandroid.GrantedPermission[k] = ( results[k] == PackageManager.PERMISSION_GRANTED );
	  // TDLog.v( "Main perm " + k + " perms " + perms[k] + " result " + results[k] );
	}
        ++ mRequestPermissionTime;
        int not_granted = TDandroid.createPermissions( mApp, mActivity, mRequestPermissionTime );
        if ( ! TDandroid.canRun( mApp, this ) ) { // if ( not_granted > 0 /* && ! TopoDroidApp.sayDialogR() */ )
          TDLog.e("Main perm " + not_granted + " not granted at time " + mRequestPermissionTime );
          // TDToast.makeLong( "Permissions not granted. Goodbye" );
          if ( mRequestPermissionTime > 2 ) { 
            finish();
          }
        } else {
          // the database is opened after the second step of envs initialization
          mApp.initEnvironmentFirst( );
          showInitDialogs( );
          resetButtonBar();
          setButtonMenu();
        }
      }
    }
  }
  /* */
  /* FIXME-16 FIXME-8 nothing */
  

  // ----------------------------------------------------------------------------
  // setup
  private TopoDroidAbout mTopoDroidAbout = null;

  static final private int SETUP_WELCOME = 0;
  static final private int SETUP_TEXTSIZE = 1;
  static final private int SETUP_BUTTONSIZE = 2;
  static final private int SETUP_DRAWINGUNIT = 3;
  static final private int SETUP_DONE = 4; // this must be the last

  void doNextSetup( int setup ) 
  { 
    switch (setup) {
      case SETUP_WELCOME: 
        mTopoDroidAbout = new TopoDroidAbout( this, this, setup );
        mTopoDroidAbout.setOnCancelListener( this );
        mTopoDroidAbout.setOnDismissListener( this );
        mTopoDroidAbout.show();
        break;
      case SETUP_TEXTSIZE: 
        (new SetupTextSizeDialog( this, this, setup, TDSetting.mTextSize )).show();
	break;
      case SETUP_BUTTONSIZE:
        (new SetupButtonSizeDialog( this, this, setup, TDSetting.mSizeButtons )).show();
	break;
      case SETUP_DRAWINGUNIT:
        (new SetupDrawingUnitDialog( this, this, setup, TDSetting.mUnitIcons )).show();
	break;
      case SETUP_DONE:
        (new SetupDoneDialog( this, this, setup )).show();
	break;
      default:
	break;
    }
  }

  /** check whether to ask user to update manual translation
   */
  private void checkManualTranslation()
  {
    if ( TDFile.hasManFile( "manifest" ) ) {
      String lang = null;
      int version = -1;
      try {
        FileReader fr = TDFile.getManFileReader( "manifest" );
        BufferedReader br = new BufferedReader( fr );
        while ( lang == null || version < 0 ) {
          String line = br.readLine();
          if ( line == null ) break;
          String[] token = TDString.noSpaces( line ).split("="); // line.trim().replaceAll("\\s+", "").split("=");
          if ( token.length > 1 ) {
            String key = token[0].toUpperCase( Locale.getDefault() );
            if ( key.equals("LANG") ) { 
              lang = token[1].toLowerCase( Locale.getDefault() );
            } else if ( key.equals("VERSION") ) {
              try {
                version = Integer.parseInt( token[1] );
              } catch ( NumberFormatException e ) {
                TDLog.e( "Main man version " + e.getMessage() );
              }
            }
          }
        }
        br.close();
      } catch ( FileNotFoundException e ) {
        TDLog.e( "Main man file " + e.getMessage() );
      } catch ( IOException e ) {
        TDLog.e( "Main man i/o " + e.getMessage() );
      }
      // TDLog.v("MAN manifest " + lang + " " + version );
      if ( lang != null && version > 0 ) {
        int res = 0;
        int man = 0;
        if ( "ru".equals( lang ) ) { 
          res = R.string.man_version_ru;
          man = R.string.user_man_ru;
        } else if ( "it".equals( lang ) ) {
          res = R.string.man_version_it;
          man = R.string.user_man_it;
        } else if ( "es".equals( lang ) ) {
          res = R.string.man_version_es;
          man = R.string.user_man_es;
        } else if ( "hu".equals( lang ) ) {
          res = R.string.man_version_hu;
          man = R.string.user_man_hu;
        } else if ( "fr".equals( lang ) ) {
          res = R.string.man_version_fr;
          man = R.string.user_man_fr;
        } else if ( "pt".equals( lang ) ) {
          res = R.string.man_version_pt;
          man = R.string.user_man_pt;
        // } else if ( "sl".equals( lang ) ) {
        //   res = R.string.man_version_sl;
        //   man = R.string.user_man_sl;
        } else if ( "cn".equals( lang ) ) {
          res = R.string.man_version_cn;
          man = R.string.user_man_cn;
        }
        if ( res > 0 ) {
          int current = Integer.parseInt( getResources().getString( res ) );
          if ( current > version ) { // prompt user
            final String url = getResources().getString( man );
            // TDLog.v( "Main man lang " + lang + " res " + res + " url " + url );
            String msg = String.format( getResources().getString( R.string.ask_manual_update ), current, version );
            TopoDroidAlertDialog.makeAlert( this, getResources(), msg, 
              new DialogInterface.OnClickListener() {
                @Override public void onClick( DialogInterface dialog, int btn ) { 
                  (new UserManDownload( url )).execute();
                }
              }
            );
          }
        }
      }
    }
  }

  // private static int mImportType;  // UNUSED
  private static ImportData mImportData = new ImportData();

  /** @return the import parameters
   */ 
  ImportData getImportData() { return mImportData; }

  /** import a survey
   * @param type   survey file format
   * @param data   import parameters
   */
  public void doImport( String type, ImportData data )
  {
    if ( ! DataHelper.isDBready() ) { // issue 168
      TDToast.makeWarn( R.string.db_not_ready );
      return;
    }
    int index = TDConst.surveyImportFormatIndex( type ); // get the format index as in TDConst
    TDLog.v( "Main import type " + type + " index " + index );
    selectImportFromProvider( index, data );
  }

  /** get the import stream from the data provider
   * @param index  file format index (@see TDConst.surveyImportFormatIndex)
   * @param data   import parameters
   * this method saves the import parameters and starts a choice of a file (of the given type)
   */
  private void selectImportFromProvider( int index, ImportData data ) // IMPORT
  {
    if ( index < 0 || index >= TDConst.getMimeTypeLength() ) {
      TDLog.e("Main import bad index " + index );
      TDToast.makeBad( String.format( getResources().getString( R.string.index_oob ), index ) );
      return;
    } 
    // TDLog.v( "selectImportFromProvider runs on " + TDLog.threadId() );
    // Intent intent = new Intent( Intent.ACTION_OPEN_DOCUMENT ); // API_19
    // intent.setType( TDConst.getMimeType( index ) );
    // intent.addCategory(Intent.CATEGORY_OPENABLE);
    // intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION); // API_19
    Intent intent = TDandroid.getOpenDocumentIntent( index ); // 20230181 replace previous lines
    // intent.putExtra( "importtype", index ); // extra is not returned to the app
    mImportData = data;
    mImportData.mType = index;
    startActivityForResult( Intent.createChooser(intent, getResources().getString( R.string.title_import_shot ) ), TDRequest.REQUEST_GET_IMPORT );
  }

  // /** handle the result of DialogR  - FIXME_R PRIVATE_STORAE = false
  //  * @param res   result: true = accepted, false = rejected
  //  * @note this is the only place where sayDialogR is cleared (false)
  //  */
  // void resultR( boolean res )
  // {
  //   if ( ! TDandroid.PRIVATE_STORAGE ) return;
  //   // TDLog.v("Main result R " + res );
  //   if ( ! res ) {
  //     TopoDroidApp.setSayDialogR( true );
  //     finish();
  //   } else {
  //     TopoDroidApp.setSayDialogR( false );
  //   }
  // }

  // EXPORT -----------------------------------------------------------------

  /** export a bunch of surveys
   * @param surveys  list of the surveys to export
   */
  void exportSurveys( final List<String> surveys )
  {
    String[] types = TDConst.surveyExportTypes( false ); // with_geo=false
    new ExportDialogShot( mActivity, this, types, R.string.title_survey_export, TDInstance.survey, surveys, false, false ).show(); // diving=false, with_name=false
  }

  /** bulk import of surveys
   */
  void importSurveys()
  {
    Intent intent = TDandroid.getOpenDocumentIntent( TDConst.FOLDER );
    // mImportData = data;
    mImportData.mType = TDConst.FOLDER;
    startActivityForResult( Intent.createChooser(intent, getResources().getString( R.string.title_import_surveys ) ), TDRequest.REQUEST_GET_IMPORT );
  }

  /** delete a bunch of surveys
   * @param surveys  list of the surveys to delete
   */
  void deleteSurveys( final List<String> surveys )
  {
    if ( surveys.size() > 0 ) {
      askDelete( surveys );
    }
  }

  /** ask confirm for bulk delete
   * @param surveys    list of surveys to delete
   */
  private void askDelete( final List<String> surveys )
  {
    int k = surveys.size();
    String question = getResources().getQuantityString( R.plurals.surveys_delete, k, k );
    TopoDroidAlertDialog.makeAlert( mActivity, getResources(), question,
      new DialogInterface.OnClickListener() {
        @Override
        public void onClick( DialogInterface dialog, int btn ) {
          doDelete( surveys );
        }
    } );
  }

  /** do delete a list of surveys
   * @param surveys    list of surveys to delete
   */
  public void doDelete( List<String> surveys )
  {
    // Thread delete_thread = new Thread() {
    //   public void run() {
        for ( String survey : surveys ) {
          TDLock.waitSurveyLock( survey );
          long sid = TopoDroidApp.mData.getSurveyId( survey );
          if ( sid > 0 ) {
            TDPath.deleteSurveyDir( survey );
            TopoDroidApp.mData.doDeleteSurvey( sid );
          }
          TDLock.releaseSurveyLock( survey );
        }
        // mApp.setSurveyFromName( null, SurveyInfo.DATAMODE_NORMAL, false, true ); // tell app to clear survey name and id - not needed
        updateList( TopoDroidApp.mData.selectAllSurveys() );
    //   }
    // };
    // delete_thread.start();
    
  }

  /** batch export
   * @param type     export type (format)
   * @param filename usedonly to get the filename extension
   * @param prefix   export prefix
   * @param first    index of first shot to export (-1: export all shos)
   * @param second   unused
   * @param survey_list ...
   * @param shared   unused
   */
  public void doExport( final String type, final String filename, final String prefix, final long first, boolean second, final List<String> survey_list, boolean shared )
  { 
    TDLog.v("Main export Type " + type + " filename " + filename + " prefix " + prefix );
    int index = TDConst.surveyFormatIndex( type );
    String extension = filename.substring( filename.lastIndexOf(".") );
    if ( index >= 0 ) {
      // N.B. zip export not supported
      Thread export_thread = new Thread() {
        public void run() {
          // TDLog.v("Main Export Thread run");
          // List< String > survey_list = TopoDroidApp.mData.selectAllSurveys();
          // ExportInfo export_info = new ExportInfo( index, null, null, first ); // fix moved down (a. pologea)
          int cnt = 0; 
          for ( String survey : survey_list ) {
            TDLock.waitSurveyLock( survey );
            String file_name = survey + extension;
            // TDLog.v("Main Export Thread Index " + index + " Exporting " + file_name + " prefix " + prefix );

            // if ( prefix != null ) export_info.prefix = survey;
            // export_info.name = file_name;
            ExportInfo export_info = new ExportInfo( index, ( prefix != null )? survey : null, file_name, first ); // each survey has its own export info (a. pologea)

            mApp.setSurveyFromName( survey, SurveyInfo.DATAMODE_NORMAL, false, false ); // all_info = false
            if ( doExportOne( survey, index, file_name, export_info, false ) ) ++cnt;   // false shared
            TDLock.releaseSurveyLock( survey );
          }
          // TDLog.v("Main Export Thread done");
          final String res = TDInstance.getResources().getQuantityString( R.plurals.export_data_batch, cnt, type, cnt );
          // runOnUiThread( 
          TDandroid.runOnMainThread(
            new Runnable() { public void run() {
              TDToast.make( res );
            }
          } );
        }
      };
      export_thread.start();
    }
  }
      

  /** export the data of one surveys
   * @param survey    survey name
   * @param index     export file format
   * @param filename  export filename - short name, eg, "survey.dat"
   * @param prefix    station name prefix (Compass, VTopo, Winkarst)
   * @note called from the public doExport()
   * @note (a. pologea) the export is run in foreground: the survey is the current survey until its file has been written
   *
   * (a. pologea) fix: batch export writes each survey while it is the current survey
   * The batch export of the main window made each survey the current survey
   * and queued its export, with one ExportInfo shared by all the surveys. The
   * queued exports ran when the loop had already moved on, so a file got the
   * station prefix of a later survey (Compass, WinKarst, VisualTopo), its shots
   * were read with the data mode (normal or diving) of the survey that was
   * current by then, and the Therion export looked for notes and sketches in
   * that survey's folders.
   * 
   * Each survey has now its own ExportInfo, and the batch runs the data export
   * in foreground, as it already did for the ZIP export: doExportDataAsync
   * honours in_foreground for the data formats too, and returns whether the
   * file was written. The export from the survey window is unchanged.
   */
  private boolean doExportOne( String survey, int index, String filename, ExportInfo export_info, boolean shared )
  {
    // TDLog.v( "Main 1-export " + survey + " filename " + filename );
    // if ( index >= 0 ) {
      if ( TDInstance.sid < 0 ) {
        // TDToast.makeBad( R.string.no_survey );
      } else {
        if ( index == TDConst.SURVEY_FORMAT_ZIP ) { // EXPORT ZIP
          return mApp.doExportDataAsync( getApplicationContext(), export_info, false, true, shared ); // uri = null
        } else {
          return mApp.doExportDataAsync( getApplicationContext(), export_info, false, true /* false */, shared ); // uri = null - (a. pologea) false -> true
        }
      }
    // } else {
    //   TDLog.e("Main 1-export neg. index " + index );
    // }
    return false;
  }

  // ----------------------------------------------------------------
  // TITLE BAR

  @Override
  public void setTitle( CharSequence t )
  {
    ((TextView)findViewById( R.id.title )).setText( t );
  }

  @Override
  public void setTitleColor( int color )
  {
    ((TextView)findViewById( R.id.title )).setTextColor( color );
  }

}
