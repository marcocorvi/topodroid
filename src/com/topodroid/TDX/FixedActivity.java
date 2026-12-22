/* @file FixedActivity.java
 *
 * @author marco corvi
 * @date jan 2016
 *
 * @brief TopoDroid survey fix point edit dialog
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 * TODO Manual test matrix
 1) GPS button:
    deny location, tap, expect the toast and dialog.
    Grant it with GPS off, expect the ask_gps_service alert.
    Test a device without GPS, expect the no_gps_hardware toast.
 2) Import buttons work with location denied.
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDLocale;
import com.topodroid.util.TDRequest;
import com.topodroid.util.TDAnalytics;
import com.topodroid.util.TDColor;
// import com.topodroid.util.TDLocale;
import com.topodroid.types.TDStatus;
import com.topodroid.prefs.TDSetting;
import com.topodroid.mag.WorldMagneticModel;
// import com.topodroid.ui.MyMenuAdapter;
import com.topodroid.ui.MyButton;
import com.topodroid.ui.MyHorizontalListView;
import com.topodroid.ui.MyHorizontalButtonView;
// import com.topodroid.ui.MyTitleBar;
import com.topodroid.help.UserManualActivity;

// import java.util.regex.Pattern;
// import java.util.Locale;

import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import android.content.Context;
// import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.pm.PackageManager;

// import android.widget.TextView;
// import android.widget.EditText;
// import android.widget.Button;
import android.widget.ArrayAdapter;
import android.view.View;

import android.net.Uri;

import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.IOException;

import java.util.List;
import java.util.ArrayList;

import android.app.Activity;
// import android.os.Bundle;

// import android.content.Context;

// import android.view.inputmethod.EditorInfo;
import android.view.KeyEvent;
// import android.view.ViewGroup.LayoutParams;

import android.widget.TextView;
// import android.widget.EditText;
import android.widget.Button;
import android.widget.ListView;
// import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
// import android.widget.TextView.OnEditorActionListener;


// import android.location.Location;
// import android.location.LocationListener;
import android.location.LocationManager;

public class FixedActivity extends MyActivity
                           implements View.OnClickListener
                           , OnItemClickListener
                           // , MyTitleBar.OnTitleBarListener
                           // // , MyTitleBar.OnTitleBarMenuListener
{
  private Context mContext;
  // private TopoDroidApp mApp; // unused
  private ListView mList;
  private FixedAdapter mFixedAdapter;

  private FixedInfo mSaveFixed;
  private int mSavePos;

  private Button[] mButton1;
  private int mNrButton1 = 0;
  private MyHorizontalListView mListView;
  private MyHorizontalButtonView mButtonView1;
  // private Button mBtHelp;   // TOOLBAR
  // private Button mBtClose;

  final static int FLAG_MOBILE_TOPOGRAPHER =  1;
  // final static int FLAG_GPX_RECORDER       =  2;
  // final static int FLAG_GPS_POSITION       =  4;
  final static int FLAG_GPS_TEST           =  8;
  // final static int FLAG_GPS_LOGGER         = 16;
  // final static int FLAG_GPS_POINT          = 32;
  private final static int FLAG_GPS_MAX    = FLAG_GPS_TEST; // FLAG_GPS_POINT;

  private boolean hasGps = false;
  private boolean hasGPSTest = false;
  private int mImportFlag  = 0; // flag import point GNSS apps
  private int mImportAppNr = 0; // number of GNSS import apps

  private Button     mMenuImage;
  private ListView   mMenu;
  // // ArrayAdapter< String > mMenuAdapter;
  // MyMenuAdapter mMenuAdapter;
  boolean onMenu;

  private static final int[] izons = {
                        R.drawable.iz_gps,
                        R.drawable.iz_plus,
                        R.drawable.iz_import,
                        R.drawable.iz_gpstest,
                        R.drawable.iz_gps_no,
                        0,
                        R.drawable.iz_import_no,
                     };
  // private static final int menus[] = {
  //                    };

  private static final int[] menus = {
                          R.string.menu_close,
                          R.string.menu_geopoint_app,
                          R.string.menu_help,
                          };

  private static final int[] help_menus = {
                          R.string.help_close_app,
                          R.string.help_geopoint_app,
                          R.string.help_help,
                        };


// -------------------------------------------------------------------
  /** DEBUG 
   * @param k flag of he current GPS app
   * @return the name of the current GPS app
   */
  private String getGpsAppName( int k ) 
  {
    if ( k == FLAG_MOBILE_TOPOGRAPHER ) { return "MobileTopographer"; }
    // if ( k == FLAG_GPX_RECORDER       ) { return "GPX Recorder"; }
    // if ( k == FLAG_GPS_POSITION       ) { return "GPS position"; }
    if ( k == FLAG_GPS_TEST           ) { return "GPStest"; }
    // if ( k == FLAG_GPS_LOGGER         ) { return "GPS logger"; }
    // if ( k == FLAG_GPS_POINT          ) { return "GPS point"; }
    return "unknown";
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) 
  {
    super.onCreate(savedInstanceState);

    getWindow().getDecorView().setSystemUiVisibility( TDSetting.mUiVisibility );

    TDandroid.setScreenOrientation( this );

    // mApp = (TopoDroidApp)getApplication();
    mContext = this;

    hasGps = TDandroid.hasGpsFeature( mContext );
    hasGPSTest  = TDandroid.hasPackage( this, "com.android.gpstest" );
    mImportFlag = TDandroid.getImportPointFlag( this );
    mImportAppNr = 0;
    // TDLog.v("FIXED activity: import flag " + mImportFlag + " has GPStest " + hasGPSTest + " has GPS " + hasGps );
    if ( mImportFlag > 0 ) {
      int app = TDSetting.mGeoImportApp;
      // TDLog.v("FIXED activity: import app [1] " + app );
      for ( int k=1; k<= FLAG_GPS_MAX; k<<=1 ) {
        if ( ( mImportFlag & k ) > 0 ) { ++mImportAppNr; } else if ( app == k ) { app = 0; }
      }
      // TDLog.v("FIXED activity: import app [2] " + app );
      if ( app == 0 ) {
        if ( ( mImportFlag & FLAG_MOBILE_TOPOGRAPHER ) > 0 ) { app =  1; }
        // else if ( ( mImportFlag & FLAG_GPX_RECORDER  ) > 0 ) { app =  2; }
        // else if ( ( mImportFlag & FLAG_GPS_POSITION  ) > 0 ) { app =  4; }
        else if ( ( mImportFlag & FLAG_GPS_TEST      ) > 0 ) { app =  8; }
        // else if ( ( mImportFlag & FLAG_GPS_LOGGER    ) > 0 ) { app = 16; }
        // else if ( ( mImportFlag & FLAG_GPS_POINT     ) > 0 ) { app = 32; }
        TDSetting.setGeoImportApp( this, app );
        // setTheTitle();
      }
      TDLog.v("FIXED activity: import app " + app + ": " + getGpsAppName( app ) );
    }
    // Bundle extras = getIntent().getExtras();
    // if ( extras != null ) {
    // }

    setContentView(R.layout.fixed_activity);

    // mBtHelp  = (Button) findViewById( R.id.button_help ); // TOOLBAR
    // mBtHelp.setOnClickListener( this );
    // mBtClose = (Button) findViewById( R.id.button_close );
    // mBtClose.setOnClickListener( this );

    mListView = (MyHorizontalListView) findViewById(R.id.listview);
    // mListView.setEmptyPlaceholder(true);
    /* int size = */ TopoDroidApp.setListViewHeight( getApplicationContext(), mListView );

    // MOBILE TOPOGRAPHER
    mNrButton1 = ( hasGPSTest )? 4 : 3;
    // if ( hasGps ) ++ mNrButton1;
    mButton1 = new Button[ mNrButton1 + 1];

    mMenu = (ListView) findViewById( R.id.menu );
    mMenu.setOnItemClickListener( this );
    setMenuAdapter( ); // in on Start()
    closeMenu();

    mList = (ListView) findViewById(R.id.fx_list);
    mList.setOnItemClickListener( this );

    // setTitleButtonMenus();
    setTheTitle();
  }

  /** make the UI buttons
   */
  private void makeButtons()
  {
    // int kz = 0; // (hasGps)? 0 : 1; // index of izons
    // for ( int k=0; k<mNrButton1; ++k ) {
    //   mButton1[k] = MyButton.getButton( mContext, this, izons[kz++] );
    // }
    mButton1[0] = MyButton.getButton( mContext, this, izons[ hasGps ? 0 : 4 ] );
    mButton1[1] = MyButton.getButton( mContext, this, izons[ 1 ] );
    mButton1[2] = MyButton.getButton( mContext, this, izons[ (mImportFlag>0) ? 2 : 6 ] );
    if ( hasGPSTest ) mButton1[3] = MyButton.getButton( mContext, this, izons[ 3 ] );

    mButton1[mNrButton1] = MyButton.getButton( mContext, null, R.drawable.iz_empty );
    mButtonView1 = new MyHorizontalButtonView( mButton1 );
    mListView.setAdapter( mButtonView1.mAdapter );

    // MENU
    mMenuImage = (Button) findViewById( R.id.handle );
    mMenuImage.setOnClickListener( this );
    TDandroid.setButtonBackground( mMenuImage, MyButton.getButtonBackground( mContext, getResources(), R.drawable.iz_menu ) );
  }

  /** life-cycle - on resume
   */
  @Override
  public void onResume()
  {
    super.onResume();
    makeButtons();
    refreshList();
  }

  /** refresh the list of fixed points
   */
  private void refreshList()
  {
    if ( TopoDroidApp.mData == null ) {
      TDLog.e("FIXED refresh list : null Data helper");
      return;
    }
    List< FixedInfo > fxds = TopoDroidApp.mData.selectAllFixed( TDInstance.sid, TDStatus.NORMAL );
    mFixedAdapter = new FixedAdapter( mContext, R.layout.message, fxds );
    mList.setAdapter( mFixedAdapter );
  }

  /** @return true if the list of fixed points contains the given point name
   * @param name   name of the point
   */
  public boolean hasFixed( String name ) { return mFixedAdapter.hasFixed( name ); }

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

    // TDLog.Log( TDLog.LOG_LOC, "Location::onItemClick pos " + pos );
    // CharSequence item = ((TextView) view).getText();
    // String value = item.toString();
    // // setListPos( position  );
    // mSaveTextView = (TextView) view;
    mSaveFixed = mFixedAdapter.get(pos);
    mSavePos   = pos;
    (new FixedDialog( mContext, this, mSaveFixed )).show();
  }

  private void addFixedPoint( final long source, 
                              final double lng,  // decimal degrees
                              final double lat,
                              final double alt,  // ellipsoid meters
                              final double acc ) // accuracy
  {
    // runOnUiThread(
    TDandroid.runOnMainThread(
      new Runnable() { public void run() {
        WorldMagneticModel wmm = new WorldMagneticModel( TDInstance.context );
        double geo = wmm.ellipsoidToGeoid( lat, lng, alt ); 
        int nr = 0;
        while ( mFixedAdapter.hasName( "#"+nr ) ) ++nr;
        addFixedPoint( "#"+nr, lng, lat, alt, geo, "", source, acc, acc );
      }
    } );
  }


  /** add a fixed point
   * @param name point station name
   * @param lng     longitude [degrees]
   * @param lat     latitude [degrees]
   * @param h_ell   ellipsoid altitude [m]
   * @param h_geo   geoid altitude [m]
   * @param comment comment
   * @param source  source type
   */
  public void addFixedPoint( String name,
                             double lng, // decimal degrees
                             double lat,
                             double h_ell,  // meters
                             double h_geo,
                             String comment,
                             long source,
                             double accur,
                             double accur_v
                           )
  {
    // TDLog.v("FIXED add point " + name + ": " + lng + " " + lat + " " + h_ell + " " + h_geo );
    if ( comment == null ) comment = "";
    FixedInfo f = addLocation( name, lng, lat, h_ell, h_geo, comment, source, accur, accur_v );
    if ( f != null ) {
      mFixedAdapter.add( f );
      mList.invalidate();
    } else {
      TDLog.e("FIXED failed database insert ");
    }
  }

  /** insert a new fixed point 
   * @param station point station name
   * @param lng     longitude
   * @param lat     latitude
   * @param h_ell   ellipsoid altitude
   * @param h_geo   geoid altitude
   * @param comment comment
   * @param source  source type
   */
  private FixedInfo addLocation( String station, double lng, double lat, double h_ell, double h_geo, String comment, long source, double accur, double accur_v )
  {
    if (  TopoDroidApp.mData == null ) return null;
    long id = TopoDroidApp.mData.insertFixed( TDInstance.sid, -1L, station, lng, lat, h_ell, h_geo, comment, 0L, source, accur, accur_v );
    // TDLog.v("FIXED new " + id + " " + station + ": " + lng + " " + lat + " H " + h_ell + " " + h_geo );
    return new FixedInfo( id, station, lng, lat, h_ell, h_geo, comment, source, accur, accur_v ); 
  }

  /** set the adapter of the menu pull-down list
   */
  void setMenuAdapter( )
  {
    // TDLog.v("MAIN set menu adapter");
    Resources res = getResources();
    ArrayAdapter< String > menu_adapter = new ArrayAdapter<String >( this, R.layout.menu );

    menu_adapter.add( res.getString( menus[0] ) ); // CLOSE
    if ( mImportAppNr > 1 ) menu_adapter.add( res.getString( menus[1] ) ); // IMPORT APP
    menu_adapter.add( res.getString( menus[2] ) ); // HELP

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

  /** handle a tap on a menu item
   * @param pos   menu item index
   */
  private void handleMenu( int pos ) 
  {
    closeMenu();
    int p = 0;
    if ( p++ == pos ) { // CLOSE 
      super.onBackPressed(); // FIXME issue 167
    } else if ( mImportAppNr > 1 && p++ == pos ) { // IMPORT APP
      int app = TDSetting.mGeoImportApp; // app cannot be 0 because mImportFlag > 0 
      do { 
        app = app * 2;
        if ( app > FLAG_GPS_MAX ) app = 1;
        if ( ( mImportFlag & app ) > 0 ) {
          TDSetting.setGeoImportApp( this, app );
          setTheTitle();
          break; // not necessary
        }
      } while ( app != TDSetting.mGeoImportApp );
    } else if ( p == pos ) { // HELP
      doHelp();
    }
  }

  @Override
  public void onClick(View v) 
  {
    if ( onMenu ) {
      closeMenu();
      return;
    }
    Button b = (Button) v;

    if ( b == mMenuImage ) {
      if ( mMenu.getVisibility() == View.VISIBLE ) {
        // TDLog.v("MENU-image tapped " + onMenu + " MENU visible ");
        mMenu.setVisibility( View.GONE );
        onMenu = false;
      } else {
        // TDLog.v("MENU-image tapped " + onMenu + " MENU not visible ");
        mMenu.setVisibility( View.VISIBLE );
        onMenu = true;
      }
      // updateDisplay();
      return;
    }

    // if ( b == mBtHelp ) { // TOOLBAR
    //   doHelp();
    //   return;
    // } else if ( b == mBtClose ) {
    //   onBackPressed(); // FIXME issue 167
    //   return;
    // }

    int k = 0;
    if ( /* k < mNrButton1 && */ b == mButton1[k++] ) { // GPS
      if ( ! hasGps ) {
        TDToast.makeWarn( R.string.no_gps_hardware ); 
      } else if ( ! TDandroid.hasLocationPermission( this ) ) {
        TDToast.makeWarn( R.string.location_no_permission );
        requestPermissions( new String[] { android.Manifest.permission.ACCESS_FINE_LOCATION }, TDRequest.REQUEST_LOCATION_PERMISSION );
      } else {
        startGpsDialog();
      }
    } else if ( /* k < mNrButton1 && */ b == mButton1[k++] ) { // ADD
      new FixedAddDialog( mContext, this /* , false */ ).show();
    } else if ( k < mNrButton1 && b == mButton1[k++] ) { // IMPORT MOBILE TOPOGRAPHER
      if ( mImportFlag > 0 ) {
        // get the file with MediaStore
        selectImportFromProvider();
        // FixedImportDialog dialog = new FixedImportDialog( mContext, this );
        // if ( dialog.getNrPoints() > 0 ) {
        //   dialog.show();
        // } else {
        //   TDToast.makeBad( R.string.MT_points_none );
        // }
      } else {
        // TODO
      }
    } else if ( k < mNrButton1 && b == mButton1[k++] ) { // START GPSTest
      TDLog.v("start GPStest activity");
      try {
        Intent intent = new Intent( Intent.ACTION_MAIN );
        intent.setClassName( "com.android.gpstest", "com.android.gpstest.ui.MainActivity" );
        startActivity( intent );
        // startActivityForResult( intent, TDRequest.REQUEST_GPSTEST ); // GpsTest does not set result
      } catch ( RuntimeException e ) {
        TDLog.e("ERROR " + e.getMessage() );
      }
    }
    // refreshList();
  }

  /** check that GPS is enabled and open the GPS dialog */
  private void startGpsDialog()
  {
    final LocationManager lm = (LocationManager)getSystemService( Context.LOCATION_SERVICE );
    if ( lm == null ) {
      TDLog.e("No location manager" );
      return;
    }
    if ( ! lm.isProviderEnabled( LocationManager.GPS_PROVIDER ) ) {
      TopoDroidAlertDialog.makeAlert( this, getResources(), getResources().getString( R.string.ask_gps_service ),
        new DialogInterface.OnClickListener() {
          @Override public void onClick( DialogInterface dialog, int btn ) {
            startActivity( new Intent( android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS ) );
          }
        } );
    } else {
      new FixedGpsDialog( mContext, this ).show();
    }
  }

  private void selectImportFromProvider( ) // GPS IMPORT
  {
    TDLog.v("FIXED import app " + TDSetting.mGeoImportApp );
    int request = 0;
    Intent intent = new Intent( Intent.ACTION_OPEN_DOCUMENT ); // API_19 - TODO use TDandroid.getOpenDocumentIntent
    if ( TDSetting.mGeoImportApp == FLAG_MOBILE_TOPOGRAPHER ) { // point-list file ".pts"
      TopoDroidApp.updateAnalytic( TDAnalytics.MOB_TOP );
      intent.setType( "application/octet-stream" );
      request = TDRequest.REQUEST_MOBILE_TOPOGRAPHER;
    // } else if ( TDSetting.mGeoImportApp == FLAG_GPX_RECORDER  ) { // gpx
    //   TopoDroidApp.updateAnalytic( TDAnalytics.GPX_REC );
    //   intent.setType( "application/octet-stream" );
    //   request = TDRequest.REQUEST_GPX_RECORDER;
    // } else if (  TDSetting.mGeoImportApp == FLAG_GPS_POSITION ) { // csv
    //   TopoDroidApp.updateAnalytic( TDAnalytics.GPS_POS );
    //   intent.setType( "text/*" );
    //   request = TDRequest.REQUEST_GPS_POSITION;
    } else if (  TDSetting.mGeoImportApp == FLAG_GPS_TEST ) { // csv
      TopoDroidApp.updateAnalytic( TDAnalytics.GPS_TST );
      intent.setType( "text/*" );
      request = TDRequest.REQUEST_GPS_TEST;
    // } else if (  TDSetting.mGeoImportApp == FLAG_GPS_LOGGER ) { // csv
    //   TopoDroidApp.updateAnalytic( TDAnalytics.GPS_LOG );
    //   intent.setType( "text/*" );
    //   request = TDRequest.REQUEST_GPS_LOGGER;
    // } else if (  TDSetting.mGeoImportApp == FLAG_GPS_POINT ) { // plain text
    //   TopoDroidApp.updateAnalytic( TDAnalytics.GPS_PT );
    //   intent.setType( "text/*" );
    //   request = TDRequest.REQUEST_GPS_POINT;
    }
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION); // API_19

    // intent.putExtra( "importtype", index ); // extra is not returned to the app
    startActivityForResult( Intent.createChooser(intent, getResources().getString( R.string.title_import_gps ) ), request );
  }


  public boolean hasLocation( String station )
  {
    return TopoDroidApp.mData.hasFixed( TDInstance.sid, station );
  }

  /** update fixed point data
   * @param fxd     fixed point
   * @param lng     longitude [degrees]
   * @param lat     latitude [degrees]
   * @param h_ell   ellipsoid altitude [m]
   * @param h_geo   geoid altitude [m]
   */
  void updateFixedData( FixedInfo fxd, double lng, double lat, double h_ell, double h_geo ) // , double accur, double accur_v )
  {
    // TDLog.v("FIXED update data " + fxd.name + ": " + lng + " " + lat + " H " + h_ell + " " + h_geo );
    TopoDroidApp.mData.updateFixedData( fxd.id, TDInstance.sid, lng, lat, h_ell, h_geo ); // , accur, accur_v );
    // mList.invalidate();
    refreshList();
  }
 
  /** update fixed point name and comment
   * @param fxd     fixed point
   * @param name    station name
   * @param comment comment
   */
  void updateFixedNameComment( FixedInfo fxd, String name, String comment )
  {
    // TDLog.v("FIXED update name " + name + " comment " + comment );
    TopoDroidApp.mData.updateFixedStationComment( fxd.id, TDInstance.sid, name, comment );
    // mList.invalidate();
    refreshList();
  }

  /** drop a fixed point
   * @param fxd     fixed point to drop (mark as deleted)
   */
  public void dropFixed( FixedInfo fxd )
  {
    // TDLog.v("FIXED drop fixed : id " + fxd.id );
    TopoDroidApp.mData.updateFixedStatus( fxd.id, TDInstance.sid, TDStatus.DELETED );
    refreshList();
  }

  /** set the survey declination
   * @param decl   declination [degree]
   */
  void setDeclination( float decl )
  {
    // TDLog.v( "set survey declination " + decl );
    TopoDroidApp.mData.updateSurveyDeclination( TDInstance.sid, decl );
  }

  private static final int CRS_CONVERSION_REQUEST = 2; // not final ?
  private static final int CRS_INPUT_REQUEST = 3;      // not final ?
  private double mFixedHGeo = 0;
  private FixedDialog mFixedDialog = null;
  private FixedAddDialog mFixedAddDialog = null;

  /** clear converted coords in a fixed point
   * @param fxd      fixed point
   */
  void clearConvertedCoords( FixedInfo fxd ) 
  {
    TopoDroidApp.mData.updateFixedCS( fxd.id, TDInstance.sid, null, 0, 0, 0, 2L, 0, 1, 1 );
    fxd.clearConverted();
  }

  /** get converted coords
   * @param dialog   fixed point edit dialog
   * @param cs_to    target CS
   * @param fxd      fixed point
   */
  void tryProj4( FixedDialog dialog, String cs_to, FixedInfo fxd )
  {
    TopoDroidApp.updateAnalytic( TDAnalytics.PROJ4 );
    if ( cs_to == null ) return;
    try {
      Intent intent = new Intent( "Proj4.intent.action.Launch" );
      intent.putExtra( "version", "1.1" );      // Proj4 version
      intent.putExtra( "request", "CRS_CONVERSION_REQUEST" ); // Proj4 request
      intent.putExtra( "cs_from", "Long-Lat" ); // NOTE MUST USE SAME NAME AS Proj4
      intent.putExtra( "cs_to", cs_to ); 
      intent.putExtra( "longitude", fxd.lng );
      intent.putExtra( "latitude",  fxd.lat );
      // intent.putExtra( "altitude",  fxd.h_ell );
      intent.putExtra( "altitude",  fxd.h_geo ); // geoid altitude
      mFixedHGeo   = fxd.h_geo;
      mFixedDialog = dialog;
      // TDLog.Log( TDLog.LOG_LOC, "CONV. REQUEST " + fxd.lng + " " + fxd.lat + " " + fxd.h_ell );
      startActivityForResult( intent, CRS_CONVERSION_REQUEST );
    } catch ( ActivityNotFoundException e ) {
      // mFixedHGeo  = 0;
      mFixedDialog = null;
      TDToast.makeBad( R.string.no_proj4 );
    }
  }

  /** request coordinates from Proj4
   * @param dialog   add dialog
   * @note called from a FixedAddDialog
   */
  void getProj4Coords( FixedAddDialog dialog )
  {
    // TDLog.v("FIXED get Proj4 coords");
    try {
      Intent intent = new Intent( "Proj4.intent.action.Launch" );
      intent.putExtra( "version", "1.1" );      // Proj4 version
      intent.putExtra( "request", "CRS_INPUT_REQUEST" ); // Proj4 request
      mFixedAddDialog = dialog;
      // TDLog.Log( TDLog.LOG_LOC, "COORD. INPUT REQUEST " );
      startActivityForResult( intent, CRS_INPUT_REQUEST );
    } catch ( ActivityNotFoundException e ) {
      mFixedAddDialog = null;
      TDToast.makeBad( R.string.no_proj4 );
    }
  }

  public void onActivityResult( int reqCode, int resCode, Intent intent )
  {
    // TDLocale.resetLocale(); // OK-LOCALE
    if ( resCode == RESULT_OK ) {
      if ( reqCode == CRS_CONVERSION_REQUEST ) {
        if ( mFixedDialog != null ) {
          Bundle bundle = intent.getExtras();
          if ( bundle != null ) {
            String cs  = bundle.getString( "cs_to" );
            double lng = bundle.getDouble( "longitude"); // CS units
            double lat = bundle.getDouble( "latitude");
            // double h_ell = bundle.getDouble( "altitude"); // Proj4 (geoid) altitude
            double h_geo = mFixedHGeo; // use geoid altitude instead of Proj4 altitude
	    long   n_dec = bundle.containsKey( "decimals" )? bundle.getLong( "decimals" ) : 2;
	    double conv  = bundle.containsKey( "convergence" )? bundle.getDouble( "convergence" ) : 0; // degrees
	    double m_to_units = bundle.containsKey( "meterstounits" )? bundle.getDouble( "meterstounits" ) : 1; // meters to CS units
	    double m_to_vunits = bundle.containsKey( "meterstovunits" )? bundle.getDouble( "meterstovunits" ) : 1; // meters to CS vert units
            // FIXME M_TO_UNITS
            lng /= m_to_units; // convert CS units to meters
            lat /= m_to_units; 
            TopoDroidApp.mData.updateFixedCS(  mFixedDialog.getFixedId(), TDInstance.sid, cs, lng, lat, h_geo, n_dec, conv, m_to_units, m_to_vunits );
            mFixedDialog.setConvertedCoords( cs, lng, lat, h_geo, n_dec, conv, m_to_units, m_to_vunits );
          }
          // mFixedHGeo   = 0;
          mFixedDialog = null;
        }
      } else if ( reqCode == CRS_INPUT_REQUEST ) {
        if ( mFixedAddDialog != null ) {
          Bundle bundle = intent.getExtras();
          if ( bundle != null ) {
            mFixedAddDialog.setCoordsGeo(
              bundle.getDouble( "longitude"),
              bundle.getDouble( "latitude"),
              bundle.getDouble( "altitude")  // geoid altitude
	      // ( bundle.containsKey( "convergence" )? bundle.getDouble( "convergence" ) : 0) // degrees
            );
          }
          mFixedAddDialog = null;
        }
      // } else if ( reqCode == TDRequest.REQUEST_GPSTEST ) {
      //   (new FixedAddDialog( mContext, this, true )).show();

      // } else if ( reqCode == TDRequest.REQUEST_GPS_LOGGER ) { // csv format: type, date-time, lat, long, accur, alt, ...
      //   Uri uri = intent.getData();
      //   try { 
      //     boolean ok = true;
      //     InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
      //     BufferedReader br = new BufferedReader( isr );
      //     String data_line = null;
      //     String line;
      //     while ( ( line = br.readLine() ) != null ) data_line = line;
      //     isr.close();
      //     if ( data_line != null ) {
      //       TDLog.v("GPS Logger: " + data_line );
      //       String[] vals = data_line.split(",");
      //       double lat = Double.parseDouble( vals[2] );
      //       double lng = Double.parseDouble( vals[3] );
      //       double acc = Double.parseDouble( vals[4] );
      //       double alt = Double.parseDouble( vals[5] );
      //       addFixedPoint( FixedInfo.SRC_GPS_LOGGER, lng, lat, alt, acc );
      //     } else {
      //       TDToast.makeBad( R.string.GPX_record_none );
      //     }
      //   } catch ( FileNotFoundException e ) {
      //     TDLog.e( "File not found " + e.getMessage() );
      //   } catch ( IOException e ) { 
      //     TDLog.e( "IO exception " + e.getMessage() );
      //   }

      // } else if ( reqCode == TDRequest.REQUEST_GPX_RECORDER ) { 
      //   Uri uri = intent.getData();
      //   try { 
      //     boolean ok = true;
      //     InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
      //     BufferedReader br = new BufferedReader( isr );
      //     String line = br.readLine();
      //     if ( line != null ) {
      //       // TDLog.v( "read " + line );
      //       if ( line.startsWith("<?xml ") ) { // GPX recorder
      //         String trkpt_line = null;
      //         // while ( ( line = br.readLine() ) != null && line.indexOf("<trkseg>") < 0 ) /* nothing */ ;
      //         while ( ( line = br.readLine() ) != null ) {
      //           if ( line.indexOf("</trkpt") > 0 ) trkpt_line = line;
      //         }
      //         if ( trkpt_line != null ) {
      //           String[] vals = trkpt_line.split("\"");
      //           double lat = Double.parseDouble( vals[1] );
      //           double lng = Double.parseDouble( vals[3] );
      //           int pos  = vals[4].indexOf("<ele>");
      //           int qos = vals[4].indexOf("</ele>");
      //           double alt = Double.parseDouble( vals[4].substring( pos+5, qos ) );
      //           addFixedPoint( FixedInfo.SRC_GPX_RECORDER, lng, lat, alt, -1 );
      //         } else {
      //           TDToast.makeBad( R.string.GPX_record_none );
      //         }
      //       }
      //     }
      //     isr.close();
      //   } catch ( FileNotFoundException e ) {
      //     TDLog.e( "File not found " + e.getMessage() );
      //   } catch ( IOException e ) { 
      //     TDLog.e( "IO exception " + e.getMessage() );
      //   }

      // } else if ( reqCode == TDRequest.REQUEST_GPS_POSITION ) {
      //   Uri uri = intent.getData();
      //   try { 
      //     boolean ok = true;
      //     InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
      //     BufferedReader br = new BufferedReader( isr );
      //     String line = br.readLine();
      //     if ( line != null ) {
      //       // TDLog.v( "read " + line );
      //       if ( line.startsWith("\"{manufacturer") ) { // GPS position estimate
      //         line = br.readLine(); // time,latitude,longitude,altitude, ...
      //         double lat = 0;
      //         double lng = 0;
      //         double alt = 0;
      //         int cnt = 0;
      //         while ( ( line = br.readLine() ) != null ) {
      //           String[] vals = line.split(",");
      //           lat += Double.parseDouble( vals[1] );
      //           lng += Double.parseDouble( vals[2] );
      //           alt += Double.parseDouble( vals[3] );
      //           cnt ++;
      //         }
      //         if ( cnt > 0 ) {
      //           lat /= cnt;
      //           lng /= cnt;
      //           alt /= cnt;
      //           addFixedPoint( FixedInfo.SRC_GPS_POSITION, lng, lat, alt, -1 );
      //         } else {
      //           TDToast.makeBad( R.string.GPS_position_none );
      //         }
      //       }
      //     }
      //     isr.close();
      //   } catch ( FileNotFoundException e ) {
      //     TDLog.e( "File not found " + e.getMessage() );
      //   } catch ( IOException e ) { 
      //     TDLog.e( "IO exception " + e.getMessage() );
      //   }

      } else if ( reqCode == TDRequest.REQUEST_GPS_TEST ) {
        Uri uri = intent.getData();
        try { 
          InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
          BufferedReader br = new BufferedReader( isr );
          String fix_line = null;
          String line;
          while ( ( line = br.readLine() ) != null ) {
            if ( line.startsWith("Fix,") ) fix_line = line;
          }
          isr.close();
          if ( fix_line != null ) {
            String[] vals = fix_line.split(",");
            double lat = Double.parseDouble( vals[2] );
            double lng = Double.parseDouble( vals[3] );
            double alt = Double.parseDouble( vals[4] );
            double acc = Double.parseDouble( vals[6] );
            addFixedPoint( FixedInfo.SRC_GPS_TEST, lng, lat, alt, acc );
          } else {
            TDToast.makeBad( R.string.GPS_position_none );
          }
        } catch ( FileNotFoundException e ) {
          TDLog.e( "File not found " + e.getMessage() );
        } catch ( IOException e ) { 
          TDLog.e( "IO exception " + e.getMessage() );
        }

      // } else if ( reqCode == TDRequest.REQUEST_GPS_POINT ) { // csv format: type, date-time, lat, long, accur, alt, ...
      //   Uri uri = intent.getData();
      //   try { 
      //     double lat=0, lng=0, alt=-1000, acc=-1;
      //     InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
      //     BufferedReader br = new BufferedReader( isr );
      //     String data_line = null;
      //     String line;
      //     int k = 0;
      //     for ( ; k<3; ++k ) {
      //       if ( ( line = br.readLine() ) == null ) break;
      //     } 
      //     if ( k == 3 ) {
      //       for ( ; k<6; ++k ) {
      //         if ( (data_line = br.readLine()) == null) break;
      //         if ( data_line != null ) {
      //           // TDLog.v("GPS Point: " + data_line );
      //           String[] vals = data_line.split(" ");
      //           switch ( k ) {
      //             case 3: 
      //               lat = Double.parseDouble( vals[0] );
      //               lng = Double.parseDouble( vals[1] );
      //               break;
      //             case 4:
      //               alt = Double.parseDouble( vals[1] );
      //               break;
      //             case 5:
      //               acc = Double.parseDouble( vals[1] );
      //               break;
      //           }
      //         }
      //       }
      //     }
      //     isr.close();
      //     if ( k == 6 ) {
      //       addFixedPoint( FixedInfo.SRC_GPS_POINT, lng, lat, alt, acc );
      //     } else {
      //       TDToast.makeBad( R.string.GPX_record_none );
      //     }
      //   } catch ( FileNotFoundException e ) {
      //     TDLog.e( "File not found " + e.getMessage() );
      //   } catch ( IOException e ) { 
      //     TDLog.e( "IO exception " + e.getMessage() );
      //   }

      } else if ( reqCode == TDRequest.REQUEST_MOBILE_TOPOGRAPHER ) {
        Uri uri = intent.getData();
        try { 
          boolean ok = true;
          String filepath = uri.getPath();
          TDLog.v("Import MT <" + filepath + ">" );
          // ParcelFileDescriptor pfd = TDsafUri.docReadFileDescriptor( uri );
          // FileReader fr = TDsafUri.docFileReader( pfd );
          // BufferedReader br = new BufferedReader( fr );

          InputStreamReader isr = new InputStreamReader( this.getContentResolver().openInputStream( uri ) );
          BufferedReader br = new BufferedReader( isr );
          String line = br.readLine();
          if ( line != null ) {
            ArrayList< String > gps_points = new ArrayList<>();
            if ( filepath.endsWith(".txt") ) { // |pt|lat|long|alt|E|N|Z|height|
              while ( line != null && ! line.startsWith( "|Point" ) ) {
                line = br.readLine();
                TDLog.v("Import MT 1 <" + line.trim() + ">" );
              }
              line = br.readLine();
              TDLog.v("Import MT 2 <" + line.trim() + ">" );
              line = br.readLine();
              TDLog.v("Import MT <" + line.trim() + ">" );
              while ( line != null ) {
                String[] vals = line.split("|");
                int len = vals.length;
                TDLog.v("length " + len );
                if ( len != 10 ) {
                  ok = false;
                  break;
                }
                gps_points.add( vals[1] + ", " + vals[2] + ", " + vals[3] + ", " + vals[4] + ", " + vals[8] );
                line = br.readLine();
                TDLog.v("Import MT <" + line.trim() + ">" );
              }
            } else if ( filepath.endsWith(".pts") ) {
              TDLog.v( "read " + line );
              do {
                // syntax: name, lat, lng, h_ell, h_geo
                // units:        dec.degree meters
                String[] vals = line.split(",");
                int len = vals.length;
                if ( len != 5 ) {
                  ok = false;
                  break;
                }
                gps_points.add( line.trim() ); // add the whole line - needed for item click processing
                line = br.readLine();
                // TDLog.v( "read " + line );
              } while ( line != null );
            } else {
              TDToast.make("Not a MobileTopographer file");
            }
            if ( ! ok ) {
              TDToast.makeBad( R.string.MT_bad_file );
            } else if ( gps_points.size() > 0 ) {
              (new FixedImportDialog( mContext, this, gps_points )).show();
            } else {
              TDToast.makeBad( R.string.MT_points_none );
            }
          }
          isr.close();
        } catch ( FileNotFoundException e ) {
          TDLog.e( "File not found " + e.getMessage() );
        } catch ( IOException e ) { 
          TDLog.e( "IO exception " + e.getMessage() );
        }
      }
    }
  }

  @Override
  protected void onDestroy() { super.onDestroy(); }

  @Override
  public void onBackPressed() { super.onBackPressed(); }

  /** handle key up event // alternative-169
   * @param code  key code
   * @param ev    key event
   */
  @Override
  public boolean onKeyUp( int code, KeyEvent event ) { return backKeyUp( code, event ); }

  /** react to a user hw key press
   * @param code key code
   * @param event key event
   * @return true if the key press has been handled
   */
  @Override
  public boolean onKeyDown( int code, KeyEvent event )
  {
    switch ( code ) {
      // case KeyEvent.KEYCODE_BACK: // HARDWARE BACK (4)
      //   onBackPressed(); // FIXME issue 167
      //   return true;
      case KeyEvent.KEYCODE_BACK: // HARDWARE BACK (4) // alternative-169
        return backKeyDown( code, event );
      case KeyEvent.KEYCODE_MENU:   // HARDWARE MENU (82)
        doHelp();
        return true;
      // case KeyEvent.KEYCODE_VOLUME_UP:   // (24)
      // case KeyEvent.KEYCODE_VOLUME_DOWN: // (25)
      default:
        // TDLog.e( "key down: code " + code );
    }
    return false;
  }

  @Override
  public void onRequestPermissionsResult( int code, String[] perms, int[] results )
  {
    super.onRequestPermissionsResult( code, perms, results );
    if ( code != TDRequest.REQUEST_LOCATION_PERMISSION ) return;
    if ( results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED ) {
      startGpsDialog();
    } else {
      if ( results.length == 0 ) return; // request interrupted
      if ( ! shouldShowRequestPermissionRationale( android.Manifest.permission.ACCESS_FINE_LOCATION ) ) {
        // "don't ask again": the system dialog will no longer appear, so point to app settings
        TopoDroidAlertDialog.makeAlert( this, getResources(), getResources().getString( R.string.location_permission_setting ),
          new DialogInterface.OnClickListener() {
            @Override public void onClick( DialogInterface dialog, int btn ) {
              startActivity( new Intent( android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                         Uri.fromParts( "package", getPackageName(), null ) ) );
            }
          } );
      }
    }
  }

  /** start user-man window with the help page of this activity
   */
  private void doHelp()
  {
    String help_page = getResources().getString( R.string.FixedActivity );
    /* if ( help_page != null ) */ UserManualActivity.showHelpPage( this, help_page );
  }

  /** react to a change in the configuration
   * @param cfg   new configuration
   */
  @Override
  public void onConfigurationChanged( Configuration cfg )
  {
    super.onConfigurationChanged( cfg );
    TDLocale.resetTheLocale();
  }

  // ----------------------------------------------------------------
  // TITLE BAR

  // @Override public void onTitleBarButton( int index ) 
  // {
  //   // only plain buttons (here 0, 2, 3)
  //   TDLog.v("Shot Window on title bar button : " + index );
  //   if ( index == 3 ) {
  //     super.onBackPressed();
  //   }
  // }

  // // @Override public void onTitleBarMenuItem( int button, int item, String text ) 
  // // {
  // //   // button == 1,2 item = 0..n-1 start DrawingWindow
  // //   TDLog.v("Fixed Window on title bar menu : " + button + " / " + item + ": " + text );
  // // }

  // private void setTitleButtonMenus( )
  // {
  //   mTitleBar = (MyTitleBar) findViewById( R.id.title );
  //   mTitleBar.setButtonSelected( 0 );
  //   mTitleBar.setButtonSelected( 1 );
  //   mTitleBar.setButtonSelected( 2 );
  //   mTitleBar.setOnTitleBarListener( this );
  //   // mTitleBar.setOnTitleBarMenuListener( this );
  // }

  // @Override
  // public void setTitle( CharSequence title ) { mTitleBar.setTitle( title ); }

  // @Override
  // public void setTitleColor( int color ) { mTitleBar.setTitleColor( color ); }

  public void setTitle( CharSequence title ) { 
    ((TextView)findViewById( R.id.title )).setText( title );
  }
  

  /** set the UI title
   */
  private void setTheTitle()
  {
    switch ( TDSetting.mGeoImportApp ) {
      case FLAG_MOBILE_TOPOGRAPHER:
        setTitle( R.string.title_fixed_mt );
        break;
      // case FLAG_GPX_RECORDER:
      //   setTitle( R.string.title_fixed_gpx_rec );
      //   break;
      // case FLAG_GPS_POSITION:
      //   setTitle( R.string.title_fixed_gps_pos );
      //   break;
      case FLAG_GPS_TEST:
        setTitle( R.string.title_fixed_gps_test );
        break;
      // case FLAG_GPS_LOGGER:
      //   setTitle( R.string.title_fixed_gps_logger );
      //   break;
      // case FLAG_GPS_POINT:
      //   setTitle( R.string.title_fixed_gps_point );
      //   break;
      default:
        setTitle( R.string.title_fixed );
    }
    // setTitleColor( TDColor.TITLE_NORMAL );
  }

}

