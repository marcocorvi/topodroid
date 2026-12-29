/* @file TDPrefCat.java
 *
 * @author marco corvi
 * @date aug 2018
 *
 * @brief TopoDroid preferences categories
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.prefs;

import com.topodroid.TDX.R;

public class TDPrefCat
{
  public static final String PREF_CATEGORY = "PrefCategory";

  // the order must be the same as TDPrefKey.mKeySet
  public static final int PREF_CATEGORY_ALL       =  0;
  public static final int PREF_CATEGORY_SURVEY    =  1;
  public static final int PREF_CATEGORY_PLOT      =  2;
  public static final int PREF_CATEGORY_CALIB     =  3;
  public static final int PREF_CATEGORY_AUTOCAL   =  4;
  public static final int PREF_CATEGORY_DEVICE    =  5;
  public static final int PREF_CATEGORY_SKETCH    =  6;
  public static final int PREF_SHOT_DATA          =  7; 
  public static final int PREF_SHOT_UNITS         =  8; 
  public static final int PREF_ACCURACY           =  9; 
  public static final int PREF_LOCATION           = 10; 
  public static final int PREF_PLOT_SCREEN        = 11; 
  public static final int PREF_TOOL_LINE          = 12; 
  public static final int PREF_TOOL_POINT         = 13; 
  // public static final int PREF_PLOT_WALLS         = 29;  // AUTOWALLS UNUSED
  public static final int PREF_PLOT_DRAW          = 14; 
  public static final int PREF_PLOT_ERASE         = 15;  // UNUSED
  public static final int PREF_PLOT_EDIT          = 16;
  public static final int PREF_CATEGORY_CAVE3D    = 17;
  public static final int PREF_DEM3D              = 18;
  public static final int PREF_WALLS3D            = 19;
  public static final int PREF_CATEGORY_GEEK      = 20; 
  public static final int PREF_GEEK_SHOT          = 21; 
  public static final int PREF_GEEK_SPLAY         = 22; 
  public static final int PREF_GEEK_PLOT          = 23; 
  public static final int PREF_GEEK_LINE          = 24; 
  public static final int PREF_GEEK_DEVICE        = 25; 
  public static final int PREF_GEEK_IMPORT        = 26; 
  public static final int PREF_GEEK_SKETCH        = 27; 
  public static final int PREF_CATEGORY_EXPORT    = 28;
  public static final int PREF_CATEGORY_IMPORT    = 29;
  public static final int PREF_CATEGORY_EXPORT_ENABLE = 30;
  public static final int PREF_CATEGORY_SVX       = 31;
  public static final int PREF_CATEGORY_TH        = 32;
  public static final int PREF_CATEGORY_DAT       = 33;
  public static final int PREF_CATEGORY_CSX       = 34;
  public static final int PREF_CATEGORY_TRO       = 35;
  public static final int PREF_CATEGORY_SVG       = 36;
  public static final int PREF_CATEGORY_SHP       = 37;
  public static final int PREF_CATEGORY_DXF       = 38;
  // public static final int PREF_CATEGORY_PNG       = 17; // NO_PNG
  public static final int PREF_CATEGORY_GPX       = 39;
  public static final int PREF_CATEGORY_KML       = 40;
  public static final int PREF_CATEGORY_CSV       = 41;
  public static final int PREF_CATEGORY_SRV       = 42;
  public static final int PREF_CATEGORY_PLY       = 43;
  public static final int PREF_CATEGORY_UI        = 44;
  // public static final int PREF_CATEGORY_LOG       = 45; // this must be the last NO_LOGS
  public static final int PREF_CATEGORY_MAX = 44; // last category

  // the order must be the same as TDPrefKey.mKeySet as above
  static int[] mTitleRes = {
    R.string.title_settings_main,     // 0
    R.string.title_settings_survey,
    R.string.title_settings_plot,
    R.string.title_settings_calib,
    R.string.title_settings_autocal,
    R.string.title_settings_device,
    R.string.title_settings_sketch,   // 6
    R.string.title_settings_shot,     
    R.string.title_settings_units,    // 8
    R.string.title_settings_accuracy,
    R.string.title_settings_location,
    R.string.title_settings_screen,   // 11
    R.string.title_settings_line,
    R.string.title_settings_point,    // 13
    // R.string.title_settings_walls, // 27 AUTOWALLS
    R.string.title_settings_draw,
    -1, // R.string.title_settings_erase,    // 15
    R.string.title_settings_edit,
    R.string.title_settings_3d,
    R.string.title_settings_dem,
    R.string.title_settings_walls3d,       // 19
    R.string.title_settings_geek,
    R.string.title_settings_geek_survey,   // 21
    R.string.title_settings_geek_splay,    // 22
    R.string.title_settings_geek_plot,
    R.string.title_settings_geek_line,     // 24
    R.string.title_settings_geek_device,   //
    R.string.title_settings_geek_import,   // 26
    R.string.title_settings_sketch,   // 5 geek_sketch
    R.string.title_settings_export,
    R.string.title_settings_import,
    R.string.title_settings_export_enable,
    R.string.title_settings_svx,     // 31
    R.string.title_settings_th,
    R.string.title_settings_dat,
    R.string.title_settings_csx,
    R.string.title_settings_tro,
    R.string.title_settings_svg,      // 36
    R.string.title_settings_shp,
    R.string.title_settings_dxf,
    // R.string.title_settings_png, // 17
    R.string.title_settings_gpx,      // 39
    R.string.title_settings_kml,      // 40
    R.string.title_settings_csv,
    R.string.title_settings_srv,      // 42
    R.string.title_settings_ply,
    R.string.title_settings_ui,
    // R.string.title_settings_log       // 4
  };

  /** settings categories
   */
  static String[] mCategories = {
    "MAIN",                 // 0 PREF_CATEGORY_ALL
    "SURVEY",
    "SKETCH",
    "CALIBRATION",
    "AUTOCALIB.",
    "DEVICE",               // 4 PREF_CATEGORY_DEVICE
    "SKETCH",
    "DATA",
    "UNITS",
    "ACCUACY",
    "LOCATION",             // 10 PREF_LOCATION
    "CANVAS",
    "LINES",
    "POINTS",
    // R.string.title_settings_walls, // 27 AUTOWALLS
    "SKETCH",
    "SKETCH",               // 15 UNUSED
    "SKETCH",               // 16 PREF_PLOT_EDIT
    "3D_VIEWER",
    "3D_VIEWER",
    "3D_VIEWER",            // 19 PREF_WALLS3D
    "MAIN",                 // 20 PREF_CATEGORY_GEEK
    "SURVEY",
    "DATA",
    "SKETCH",               // 23 PREF_GEEK_PLOT
    "LINES",
    "DEVICE",
    "IMPORT",
    "SKETCH",
    "EXPORT",               // 28 PREF_CATEGORY_EXPORT
    "IMPORT",
    "EXPORT_ENABLE",
    "EXPORT_SURVEX",        // 31 PREF_CATEGORY_SVX
    "EXPORT_THERION",
    "EXPORT_COMPASS",
    "EXPORT_CSURVEY",
    "EXPORT_VISUALTOPO",    // 35
    "EXPORT_SVG",
    "EXPORT_SHAPEFILE",
    "EXPORT_DXF",
    // R.string.title_settings_png, // 17
    "EXPORT_GPX",           // 39 PREF_CATEGORY_GPX
    "EXPORT_KML",
    "EXPORT_CSV",
    "EXPORT_WALLS",
    "EXPORT_POLYGON",
    "UI",                   // 44
    // R.string.title_settings_log       // 43
  };
}
