/* @file MyActivity.java
 *
 * @author marco corvi
 * @date oct 2014
 *
 * @brief TopoDroid 
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDLog;
import com.topodroid.util.TDRequest;
import com.topodroid.ui.MyTitleBar;
import com.topodroid.prefs.TDSetting;
import com.topodroid.types.PlotType;
import com.topodroid.types.TDStatus;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ActivityNotFoundException;

import android.window.OnBackInvokedDispatcher;
import android.window.OnBackInvokedCallback;

import android.view.KeyEvent;
import android.view.View;

import androidx.annotation.RequiresApi;

import java.util.List;

abstract public class MyActivity extends Activity
                                 implements MyTitleBar.OnTitleBarListener
                                 , MyTitleBar.OnTitleBarMenuListener
{
  protected TopoDroidApp mApp = null;
  protected DataHelper mApp_mData = null;
  protected DeviceHelper mApp_mDData = null;

  protected Activity mActivity = null;
  protected MyTitleBar mTitleBar = null;

  // issua 169 - this should be implemente from API 33 onward
  @RequiresApi( 36 )
  private static class Api33
  {
    private static final java.util.Map< MyActivity, OnBackInvokedCallback > sCallbacks = new java.util.WeakHashMap<>();

    static void registerBack( MyActivity d )
    {
      // TDLog.v("*** Item Drawer register BACK");
      OnBackInvokedCallback cb = d::onBackPressed;
      sCallbacks.put( d, cb );
      d.getOnBackInvokedDispatcher().registerOnBackInvokedCallback( OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb );
    }

    static void unregisterBack( MyActivity d )
    {
      // TDLog.v("*** Item Drawer unregister BACK");
      OnBackInvokedCallback cb = sCallbacks.remove( d );
      if ( cb != null ) {
        d.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback( cb );
      }
    }
  }

  @Override
  public void onBackPressed()
  {
    // TDLog.v("*** my Activity BACK pressed");
    finish();
  }

// issue 170
  @Override
  protected void onCreate( Bundle savedInstanceState )
  {
    super.onCreate( savedInstanceState );
    registerBackCallback();
  }

  @Override protected void onDestroy() 
  {
    unregisterBackCallback();
    super.onDestroy();
  }

  private void registerBackCallback()
  {
    if ( android.os.Build.VERSION.SDK_INT >= 33 ) {
      Api33.registerBack( this );
    }
  }
  
  private void unregisterBackCallback()
  {
    if ( android.os.Build.VERSION.SDK_INT >= 33 ) {
      Api33.unregisterBack( this );
    }
  }

  /** handle BACK key up event // alternative-169
   * @param code  key code
   * @param ev    key event
   */
  protected boolean backKeyUp( int code, KeyEvent event )
  {
    if ( TDandroid.BELOW_API_36 && code == KeyEvent.KEYCODE_BACK ) {
      if ( event.isTracking() && ! event.isCanceled() ) {
        return true;
      }
    }
    return false;
  }

  /** handle BACK key down event // alternative-169
   * @param code  key code
   * @param ev    key event
   */
  protected boolean backKeyDown( int code, KeyEvent event )
  {
    if ( TDandroid.BELOW_API_36 && code == KeyEvent.KEYCODE_BACK ) {
      onBackPressed();
      event.startTracking();
      return true;
    }
    return false;
  }

  /** a runtime-permission request waiting for the user's answer
   */
  private static class PendingRequest
  {
    Runnable action = null; // action to run if the permission is granted
    Runnable denied = null; // action to run if the permission is not granted (can be null)
  }

  private final PendingRequest mCameraRequest = new PendingRequest();
  private final PendingRequest mAudioRequest  = new PendingRequest();

  // --- CAMERA

  /** run an action that needs the CAMERA permission, requesting the permission first if necessary
   * @param action   action to run once the permission is granted
   */
  void runWithCameraPermission( Runnable action )
  {
    runWithCameraPermission( action, null );
  }

  /** run an action that needs the CAMERA permission, requesting the permission first if necessary
   * @param action     action to run once the permission is granted
   * @param on_denied  action to run if the permission is not granted (can be null)
   */
  protected void runWithCameraPermission( Runnable action, Runnable on_denied )
  {
    runWithPermission( TDandroid.hasCameraPermission( this ), android.Manifest.permission.CAMERA,
                       TDRequest.REQUEST_CAMERA_PERMISSION, mCameraRequest, action, on_denied );
  }

  // --- AUDIO

  /** run an action that needs the RECORD_AUDIO permission, requesting the permission first if necessary
   * @param action   action to run once the permission is granted
   */
  void runWithAudioPermission( Runnable action )
  {
    runWithAudioPermission( action, null );
  }

  /** run an action that needs the RECORD_AUDIO permission, requesting the permission first if necessary
   * @param action     action to run once the permission is granted
   * @param on_denied  action to run if the permission is not granted (can be null)
   */
  protected void runWithAudioPermission( Runnable action, Runnable on_denied )
  {
    runWithPermission( TDandroid.hasAudioPermission( this ), android.Manifest.permission.RECORD_AUDIO,
                       TDRequest.REQUEST_AUDIO_PERMISSION, mAudioRequest, action, on_denied );
  }

  // --- common

  /** run an action that needs a runtime permission, requesting the permission first if necessary
   * @param granted     whether the permission is already granted (checked live by the caller)
   * @param permission  permission name
   * @param req_code    request code
   * @param pending     where to keep the actions waiting for the answer
   * @param action      action to run once the permission is granted
   * @param on_denied   action to run if the permission is not granted (can be null)
   */
  private void runWithPermission( boolean granted, String permission, int req_code, PendingRequest pending,
                                  Runnable action, Runnable on_denied )
  {
    if ( granted ) {
      action.run();
    } else {
      pending.action = action;
      pending.denied = on_denied;
      requestPermissions( new String[] { permission }, req_code );
    }
  }

  /** handle the answer to a request of a single runtime permission
   * @param permission  permission name
   * @param pending     the actions waiting for the answer
   * @param results     grant results
   * @param res_setting message when the permission is permanently denied (the app settings are opened)
   * @param res_denied  message when the permission is denied
   */
  private void handlePermissionResult( String permission, PendingRequest pending, int[] results, int res_setting, int res_denied )
  {
    Runnable action = pending.action;
    Runnable denied = pending.denied;
    pending.action = null;
    pending.denied = null;

    if ( results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED ) {
      if ( action != null ) action.run();
      return;
    }
    // not granted (an empty result means the request was interrupted: nothing to tell the user)
    if ( denied != null ) denied.run();
    if ( results.length > 0 ) {
      if ( ! shouldShowRequestPermissionRationale( permission ) ) {
        // permanently denied: the system will no longer show the prompt
        TDToast.makeWarn( res_setting );
        TDandroid.openAppSettings( this );
      } else {
        TDToast.makeWarn( res_denied );
      }
    }
  }

  /** handle the result of a runtime permission request
   * @param reqCode  request code
   * @param perms    requested permissions
   * @param results  grant results
   */
  @Override
  public void onRequestPermissionsResult( int reqCode, String[] perms, int[] results )
  {
    super.onRequestPermissionsResult( reqCode, perms, results );
    if ( reqCode == TDRequest.REQUEST_CAMERA_PERMISSION ) {
      handlePermissionResult( android.Manifest.permission.CAMERA, mCameraRequest, results,
                              R.string.camera_permission_setting, R.string.camera_no_permission );
    } else if ( reqCode == TDRequest.REQUEST_AUDIO_PERMISSION ) {
      handlePermissionResult( android.Manifest.permission.RECORD_AUDIO, mAudioRequest, results,
                              R.string.audio_permission_setting, R.string.audio_no_permission );
    }
  }

  // TITLE BAR -----------------------------------------------------

  /** switch to another activity
   */
  protected void switchTo( Class<?> target )
  {
    Intent intent = new Intent( this, target );
    intent.addFlags( Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP );
    startActivity( intent );
    overridePendingTransition( 0, 0 ); // looks like a TAB switch
    finish();
  }
  
  /** switch to main activity
   */
  protected void goToMain()
  {
    Intent intent = new Intent( this, MainWindow.class );
    intent.addFlags( Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP ); // claude: no FLAG_ACTIVITY_SINGLE_TOP
    startActivity( intent );
    overridePendingTransition( 0, 0 ); // looks like a TAB switch
    finish();
  }

  // CUTOUT -----------------------------------------------------------------
  private void padRootView()
  {
    
    final View root = findViewById( R.id.root_view );
    root.setOnApplyWindowInsetsListener( new View.OnApplyWindowInsetsListener() {
      @Override
      public android.view.WindowInsets onApplyWindowInsets( View v, android.view.WindowInsets insets )
      {
        int left   = insets.getSystemWindowInsetLeft();
        int right  = insets.getSystemWindowInsetRight();
        int top    = insets.getSystemWindowInsetTop();
        int bottom = insets.getSystemWindowInsetBottom();
        TDLog.v("insets " + left + " " + top + " " + right + " " + bottom );
        if ( TDandroid.AT_LEAST_API_28 && TDSetting.mCutoutPadding ) {
          TDLog.v("apply cutout padding");
          android.view.DisplayCutout cutout = insets.getDisplayCutout();
          if ( cutout != null ) {
            TDLog.v( "cutout " + cutout.getSafeInsetLeft() + " " + cutout.getSafeInsetTop() + " " + cutout.getSafeInsetRight() + " " + cutout.getSafeInsetBottom() );

            left    = Math.max( left,   cutout.getSafeInsetLeft() );
            right   = Math.max( right,  cutout.getSafeInsetRight() );
            top     = Math.max( top,    cutout.getSafeInsetTop() );
            bottom  = Math.max( bottom, cutout.getSafeInsetBottom() );
          } else {
            TDLog.e("null cutout");
          }
        } else {
          TDLog.v("do not apply cutout padding");
        }
        if ( TDSetting.mCutoutPadding ) {
          if ( TDandroid.AT_LEAST_API_29 ) {
            android.view.DisplayCutout dc = getWindowManager().getDefaultDisplay().getCutout();
            if ( dc != null ) {
              top = Math.max( top, dc.getSafeInsetTop() );
              TDLog.v("dc " + dc.getSafeInsetTop() + " top " + top );
            }
          }
          if ( top == 0 && TDandroid.AT_LEAST_API_30 ) {
            int status = insets.getInsetsIgnoringVisibility( android.view.WindowInsets.Type.statusBars() ).top;
            top = Math.max( top, status );
            TDLog.v("status " + status + " top " + top );
          }
          if ( top == 0 ) {
            int id = getResources().getIdentifier( "status_bar_height", "dimen", "android" );
            if ( id > 0 ) top = getResources().getDimensionPixelSize( id );
            TDLog.v("id " + id + " top " + top );
          }
        }
        if ( TDSetting.mTitleBar2 ) {
          final int l = left, r = right, t = top, b = bottom;
          final View view = v;
          view.post( new Runnable() {
            @Override public void run() {
              int[] loc = new int[2];
              view.getLocationOnScreen( loc );
              TDLog.v("title bar view loc " + loc[0] + " " + loc[1] );
              view.setPadding( l, Math.max( 0, t-loc[1]), r, b );
            }
          } );
        } else {
          v.setPadding( left, top, right, bottom );
        }
        return insets;
      }
    } );
  }
  
  public void onTitleBarButton( int index ) { }

  public void onTitleBarMenuItem( int button, int item, String text ) { }

  protected void setTitleButtonMenus( boolean with_new, int selected )
  {
    mTitleBar = (MyTitleBar) findViewById( R.id.title_bar );
    mTitleBar.setButtonSelected( selected );
    mTitleBar.setOnTitleBarListener( this );
    mTitleBar.setOnTitleBarMenuListener( this );
    List< PlotInfo > plans     = mApp_mData.selectAllPlotsWithType( TDInstance.sid, TDStatus.NORMAL, PlotType.PLOT_PLAN );
    List< PlotInfo > extended  = mApp_mData.selectAllPlotsWithType( TDInstance.sid, TDStatus.NORMAL, PlotType.PLOT_EXTENDED );
    List< PlotInfo > projected = mApp_mData.selectAllPlotsWithType( TDInstance.sid, TDStatus.NORMAL, PlotType.PLOT_PROJECTED );
    TDLog.v("plots " + plans.size() + " " + extended.size() + " " + projected.size() + " with_new " + with_new );
    int add_new = ( TDSetting.mTitlePlotNew && with_new )? 1 : 0;
    String[] names1 = new String[ plans.size() + add_new ];
    int kk = 0;
    if ( TDSetting.mTitlePlotNew && with_new ) names1[kk++] = "NEW";
    for ( PlotInfo plot : plans ) names1[kk++] = plot.name;
    mTitleBar.setButtonMenu( 1, names1 );
    //
    String[] names2 = new String[ extended.size() + projected.size() + add_new ];
    kk = 0;
    if ( TDSetting.mTitlePlotNew && with_new ) names2[kk++] = "NEW";
    for ( PlotInfo plot : extended  ) names2[kk++] = plot.name;
    for ( PlotInfo plot : projected ) names2[kk++] = plot.name;
    mTitleBar.setButtonMenu( 2, names2 );
  }

  protected void setContent( int res_id )
  {
    getWindow().getDecorView().setSystemUiVisibility( TDSetting.mUiVisibility );
    TDandroid.setScreenOrientation( this );
    if ( TDandroid.AT_LEAST_API_28 ) {
      android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
      lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
      getWindow().setAttributes( lp );
    }
    setContentView( res_id );
    padRootView();
  }
  
  protected void keepScreenAlive( )
  {
    if ( TDSetting.mScreenAlive ) {
      getWindow().addFlags( android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON );
    } else {
      getWindow().clearFlags( android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON );
    }
  }
}
