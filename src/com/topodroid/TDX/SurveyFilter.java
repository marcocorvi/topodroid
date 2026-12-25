/* @file SurveyFilter.java
 *
 * @author apgeo
 * @date dec 2026
 *
 * @brief TopoDroid filter of the survey list in the main window
 *
 * For now the filter is a text, matched against the survey names with TDTextMatch
 * (tolerant to case, accents and small typing errors).
 * Further criteria (e.g., survey date, team, description) can be added here:
 * the main window only uses setText(), isEmpty() and apply().
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.TDX;

import com.topodroid.util.TDTextMatch;

import java.util.List;

class SurveyFilter
{
  private String mText = ""; // search text

  /** set the search text
   * @param text   search text (null for no text)
   */
  void setText( String text ) { mText = ( text == null )? "" : text.trim(); }

  /** @return the search text
   */
  String getText() { return mText; }

  /** @return true if the filter lets every survey through
   */
  boolean isEmpty() { return TDTextMatch.words( mText ).length == 0; }

  /** @return the surveys that pass the filter, best matches first
   * @param names   survey names
   */
  List< String > apply( List< String > names )
  {
    return TDTextMatch.filter( names, mText );
  }
}
