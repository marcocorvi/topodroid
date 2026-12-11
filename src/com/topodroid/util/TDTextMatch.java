/* @file TDTextMatch.java
 *
 * @author apgeo
 * @date dec 2026
 *
 * @brief TopoDroid tolerant text matching (used to filter name lists)
 *
 * A query is split into words; a text matches if every word matches.
 * A word matches exactly (prefix, start of a word, anywhere in the text)
 * or approximately, with a few typing errors (insertion, deletion, substitution,
 * swap of two adjacent letters). Case, accents and the separators "_-." are ignored.
 * Approximate matches are kept only if no text matches exactly, and words with digits
 * must match exactly (so that "cave2024" does not match "cave2025").
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TDTextMatch
{
  public static final int NO_MATCH = -1;

  // score of a word match: the lower the better
  private static final int SCORE_EQUAL     = 0; // the text is the word
  private static final int SCORE_PREFIX    = 1; // the text starts with the word
  private static final int SCORE_WORD      = 2; // a word of the text starts with the word
  private static final int SCORE_INSIDE    = 3; // the word is inside the text
  private static final int SCORE_APPROX    = 100; // plus the number of errors

  /** @return the text in the form used for matching: lowercase, without accents, separators as spaces
   * @param text   text
   */
  public static String normalize( String text )
  {
    if ( text == null ) return "";
    String ret = Normalizer.normalize( text, Normalizer.Form.NFD ).replaceAll( "\\p{M}+", "" );
    ret = ret.toLowerCase( Locale.US ).replaceAll( "[_\\-.\\s]+", " " );
    // letters that NFD does not decompose
    ret = ret.replace( '\u0142', 'l' ).replace( '\u00f8', 'o' ).replace( '\u0111', 'd' ) // l-stroke, o-slash, d-stroke
             .replace( "\u00df", "ss" ).replace( "\u00e6", "ae" ).replace( "\u0153", "oe" ); // sharp-s, ae, oe
    return ret.trim();
  }

  /** @return the words of the query
   * @param query   query
   */
  public static String[] words( String query )
  {
    String q = normalize( query );
    if ( q.length() == 0 ) return new String[0];
    return q.split( " " );
  }

  /** @return the number of typing errors tolerated for a word
   * @param len   word length
   */
  static int maxErrors( int len )
  {
    if ( len <= 4 ) return 0;
    if ( len <= 8 ) return 1;
    return 2;
  }

  /** @return the score of the text for the query, NO_MATCH if the text does not match
   * @param query   query
   * @param text    text
   * @note an empty query matches every text with score 0
   */
  public static int score( String query, String text )
  {
    return score( words( query ), normalize( text ) );
  }

  /** @return the score of a normalized text for the query words, NO_MATCH if the text does not match
   * @param words   query words, as returned by words()
   * @param text    normalized text
   */
  public static int score( String[] words, String text )
  {
    int ret = 0;
    for ( String word : words ) {
      int s = wordScore( word, text );
      if ( s == NO_MATCH ) return NO_MATCH;
      ret += s;
    }
    return ret;
  }

  /** @return the score of a word in a normalized text, NO_MATCH if the word does not match
   * @param word   query word (normalized)
   * @param text   normalized text
   */
  static int wordScore( String word, String text )
  {
    if ( text.equals( word ) ) return SCORE_EQUAL;
    if ( text.startsWith( word ) ) return SCORE_PREFIX;
    int pos = text.indexOf( word );
    if ( pos > 0 ) {
      for ( ; pos > 0; pos = text.indexOf( word, pos + 1 ) ) {
        if ( text.charAt( pos - 1 ) == ' ' ) return SCORE_WORD;
      }
      return SCORE_INSIDE;
    }
    String compact = text.replace( " ", "" ); // the word may join parts of the text, e.g., "cave1" in "cave 12"
    if ( compact.startsWith( word ) ) return SCORE_PREFIX;
    if ( compact.contains( word ) ) return SCORE_INSIDE;
    if ( hasDigit( word ) ) return NO_MATCH;
    int max = maxErrors( word.length() );
    if ( max == 0 ) return NO_MATCH;
    int err = approxDistance( word, text, max );
    return ( err <= max )? SCORE_APPROX + err : NO_MATCH;
  }

  /** @return true if the word contains a digit
   * @param word   word
   */
  private static boolean hasDigit( String word )
  {
    for ( int k = 0; k < word.length(); ++k ) if ( Character.isDigit( word.charAt( k ) ) ) return true;
    return false;
  }

  /** @return the least number of edits that turn the word into a substring of the text
   *          (Levenshtein distance with swaps of adjacent letters); a value above max if it exceeds max
   * @param word   word
   * @param text   text
   * @param max    largest distance of interest
   */
  static int approxDistance( String word, String text, int max )
  {
    int m = word.length();
    int n = text.length();
    if ( m == 0 ) return 0;
    // d[i][j] = distance between the first i chars of the word and a substring of the text ending at j
    int[][] d = new int[m+1][n+1];
    for ( int i = 1; i <= m; ++i ) d[i][0] = i;
    int best = m;
    for ( int j = 1; j <= n; ++j ) {
      char tc = text.charAt( j - 1 );
      for ( int i = 1; i <= m; ++i ) {
        char wc = word.charAt( i - 1 );
        int v = d[i-1][j-1] + ( ( wc == tc )? 0 : 1 );
        if ( d[i-1][j] + 1 < v ) v = d[i-1][j] + 1;
        if ( d[i][j-1] + 1 < v ) v = d[i][j-1] + 1;
        if ( i > 1 && j > 1 && wc == text.charAt( j - 2 ) && word.charAt( i - 2 ) == tc && d[i-2][j-2] + 1 < v ) v = d[i-2][j-2] + 1;
        d[i][j] = v;
      }
      if ( d[m][j] < best ) best = d[m][j];
    }
    return ( best <= max )? best : max + 1;
  }

  /** @return the items that match the query, best matches first (items that match equally well keep their order)
   * @param items   items
   * @param query   query
   * @note an empty query returns all the items in their order;
   *       approximate matches are returned only if no item matches exactly
   */
  public static List< String > filter( List< String > items, String query )
  {
    String[] words = words( query );
    if ( words.length == 0 ) return new ArrayList<>( items );
    List< String > ret = new ArrayList<>();
    List< Integer > scores = new ArrayList<>();
    for ( String item : items ) {
      int s = score( words, normalize( item ) );
      if ( s == NO_MATCH ) continue;
      int k = ret.size();
      while ( k > 0 && scores.get( k - 1 ) > s ) --k; // insertion keeps the order of equal scores
      ret.add( k, item );
      scores.add( k, s );
    }
    if ( scores.size() > 0 && scores.get( 0 ) < SCORE_APPROX ) { // drop the approximate matches
      int k = scores.size();
      while ( scores.get( k - 1 ) >= SCORE_APPROX ) --k;
      return new ArrayList<>( ret.subList( 0, k ) );
    }
    return ret;
  }

}
