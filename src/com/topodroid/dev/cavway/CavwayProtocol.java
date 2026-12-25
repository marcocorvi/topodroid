/* @file CavwayProtocol.java
 *
 * @author Siwei Tian
 * @date July 2024
 *
 * @brief TopoDroid Cavway data protocol
 * --------------------------------------------------------
 *  Copyright This software is distributed under GPL-3.0 or later
 *  See the file COPYING.
 * --------------------------------------------------------
 */
package com.topodroid.dev.cavway;

import com.topodroid.TDX.TopoDroidApp;
import com.topodroid.TDX.ListerHandler;
// import com.topodroid.dev.DataType;
import com.topodroid.dev.DataType;
import com.topodroid.dev.Device;
import com.topodroid.dev.TopoDroidProtocol;
import com.topodroid.packetX.MemoryOctet;
import com.topodroid.packetX.MemoryData;
import com.topodroid.packetX.CavwayData;
import com.topodroid.util.TDLog;
import com.topodroid.util.TDUtil;
import com.topodroid.prefs.TDSetting;

import android.annotation.SuppressLint;
import android.content.Context;
// import android.os.Handler;

// import java.io.IOException;

import java.util.Locale;

public class CavwayProtocol extends TopoDroidProtocol
{
  private final static String TAG = "CAVWAY PROTO ";
  private final static boolean LOG = false;

  private final CavwayComm mComm;
  private final ListerHandler mLister;

  public static final float ABSSCALE            = 10000;
  public static final float ANGLESCALE          = (float)(360.0 / 0xFFFF);

  public static final int PACKET_INFO_SHOTDATA  = 0x03;
  public static final int PACKET_INFO_CALIDATA  = 0x04;
  public static final int PACKET_INFO_TIMESTAMP = 0x05;

  public static final int PACKET_REPLY          = 0x10;
  public static final int PACKET_INFO_SERIALNUM = 0x11;
  public static final int PACKET_INFO_FIRMWARE  = 0x12;
  public static final int PACKET_INFO_HARDWARE  = 0x13;
  public static final int PACKET_STATUS         = 0x14;
  public static final int PACKET_WRITE_REPLY    = 0x15;
  public static final int PACKET_COEFF          = 0x16;
  public static final int PACKET_FLASH_CHECKSUM = 0x17;
  public static final int PACKET_FLASH_BYTES_1  = 0x18;
  public static final int PACKET_FLASH_BYTES_2  = 0x19;
  public static final int PACKET_SIGNATURE      = 0x1A;

  public static final int PACKET_MEASURE_DATA   = 0x20;
  // public static final int PACKET_SHOT_DATA   = 0x21; // PACKET_MEASURE_DATA | 0x01
  public static final int PACKET_CALIB_DATA  = 0x22; // PACKET_MEASURE_DATA | 0x02

  public static final int PACKET_NONE           = 0;
  public static final int PACKET_OOB            = 0x0f;
  public static final int PACKET_ERROR          = 0x80;

  // public long mG2X, mG2Y, mG2Z;
  // public long mM2X, mM2Y, mM2Z;

  public String mFirmVer;
  public String mHardVer;
  public long mTimeStamp;

  public byte[] mRepliedData;
  public int mCheckCRC;
  public int mFwOpReturnCode;    //0: OK  1: Flash Error 2: Addr or CRC error

  public byte[] mMeasureDataPacket1;
  public byte[] mMeasureDataPacket2;

  public byte[] mFlashBytes;
  //public int mPacketType;

  private byte[] mPacketBytes;

  private int mCavwayFlag = 0; // complementary values than in the device packet
  // 7: feature
  // 6: border
  // 5: backshot
  // 4: generic
  // 3,2,1: unused
  // 0: no-flag
  public String mComment = "";

  void resetRepliedData()
  {
    if ( mRepliedData != null ) {
      int len = mRepliedData.length;
      for ( int i=0; i<len; ++i ) mRepliedData[i] = 0;
    }
  }

  /** @return the shot timestamp [s]
   */
  @Override
  public long getTimeStamp() { return mTime; }

  /** @return the shot Cavway flag: 0=none, 4=generic, 5=backsight, 6=ridge, 7=feature
   */
  @Override
  public int getCavwayFlag() { return mCavwayFlag; }

  /** cstr
   * @param ctx      context
   * @param app      application
   * @param lister   data lister
   * @param device   BT device
   * @param comm     DistoX BLE comm object
   */
  public CavwayProtocol(Context ctx, TopoDroidApp app, ListerHandler lister, Device device, CavwayComm comm )
  {
    super( device, ctx );
    if ( LOG ) TDLog.v( TAG + "cstr");
    mLister = lister;
    mComm   = comm;
    mRepliedData = new byte[4];
    mFlashBytes  = new byte[256];
    mPacketBytes = new byte[ CavwayData.SIZE ];
    for ( int k=0; k< CavwayData.SIZE ; ++k ) mPacketBytes[k] = (byte)0xa5;
  }

  /** handle a Cavway packet
   * @param packetdata   Cavway  packet (64 bytes)
   */
  // public int handleCavwayPacket( CavwayData packet )
  public int handleCavwayPacket(byte [] packetdata)
  {
    // byte[] packetdata = packet.getData();

    // if ( LOG ) {
    //   StringBuilder sb = new StringBuilder();
    //   for ( byte b : packetdata ) sb.append( String.format(" %02x", b ) );
    //   TDLog.v( TAG + "packet " + packetdata.length + ": " + sb.toString() );
    // }

    byte flag = packetdata[1];   // leg, err flag
    mCavwayFlag = ( (flag >> 1) & 0x7 ) ^ 0x7; // cavway flag: this uses the complementary values than in the device
    // boolean is_scan = (packetdata[1] & (0x01<<6)) == 0;
    // if ( is_scan ) mCavwayFlag != (1<<4);
    // TDLog.v( String.format( "Cavway byte[1] %02X", flag ) ); // DEBUG check the flag values
    // 0x9F = 1001.1111 = start of scan
    // 0xBF = 1011.1111 = continue of scan

    mTime = MemoryOctet.toLong(packetdata[20],packetdata[19],packetdata[18],packetdata[17]);
    //mTime = ((long)packetdata[20] << 24 | (long)packetdata[19] << 16 | (long)packetdata[18] << 8 | (long)packetdata[17]);

    // double d = (packetdata[2] << 16) + MemoryOctet.toInt( packetdata[4], packetdata[3] );
    // double b = MemoryOctet.toInt( packetdata[6], packetdata[5] );  //AZM
    // double c = MemoryOctet.toInt( packetdata[8], packetdata[7] );  //INCL
    // double r = MemoryOctet.toInt( packetdata[10], packetdata[9] ); //ROLL
    mDistance = CavwayData.toLaser( packetdata );   // d / 1000.0;
    mBearing  = CavwayData.toAzimuth( packetdata ); // b * 180.0 / 32768.0; // 180/0x8000;
    mClino    = CavwayData.toClino( packetdata );   // c * 90.0  / 16384.0; // 90/0x4000;
    // if ( c >= 32768 ) { mClino = (65536 - c) * (-90.0) / 16384.0; }
    mRoll     = CavwayData.toRoll( packetdata );    // r * 180.0 / 32768.0; // 180/0x8000;

    double acc = MemoryOctet.toInt( packetdata[12], packetdata[11] ); // FIXME use CavwayDaya ?
    double mag = MemoryOctet.toInt( packetdata[14], packetdata[13] );
    mAcceleration = acc;
    mMagnetic     = mag;

    // double dip = MemoryOctet.toInt( packetdata[16], packetdata[15] );
    // mDip = dip * 90.0  / 16384.0; // 90/0x4000;
    // if ( dip >= 32768 ) { mDip = (65536 - dip) * (-90.0) / 16384.0; }
    mDip = CavwayData.toDip1( packetdata );

    // for shots encode G1x,G2x in a long
    mGX = CavwayData.toRawGx( packetdata );
    mGY = CavwayData.toRawGy( packetdata );
    mGZ = CavwayData.toRawGz( packetdata );
    // mGX = CavwayData.toRawG1x( packetdata );
    // mGY = CavwayData.toRawG1y( packetdata );
    // mGZ = CavwayData.toRawG1z( packetdata );

    // encode M1x,M2x in a long
    mMX = CavwayData.toRawMx( packetdata );
    mMY = CavwayData.toRawMy( packetdata );
    mMZ = CavwayData.toRawMz( packetdata );
    // mMX = CavwayData.toRawM1x( packetdata );
    // mMY = CavwayData.toRawM1y( packetdata );
    // mMZ = CavwayData.toRawM1z( packetdata );

    // mG2X = CavwayData.toRawG2x( packetdata );
    // mG2Y = CavwayData.toRawG2y( packetdata );
    // mG2Z = CavwayData.toRawG2z( packetdata );

    // mM2X = CavwayData.toRawM2x( packetdata );
    // mM2Y = CavwayData.toRawM2y( packetdata );
    // mM2Z = CavwayData.toRawM2z( packetdata );

    byte[] errorbytes = new byte[9];
    for (int i = 0; i < 9; i++)
      errorbytes[i] = packetdata[45 + i];
    mComment = parseErrInfo(errorbytes);

    return ( packetdata[0] == 0x01 )? DataType.PACKET_DATA 
         : ( packetdata[0] == 0x02 )? DataType.PACKET_G    //definite a new identifier? PACKET_G not suitable
         : ( ( packetdata[0] & MemoryOctet.BYTE_PACKET_OVER_BAND ) == 0 )? DataType.PACKET_OOB
         : PACKET_NONE;
  }

  /** report only errors above 1 % (abs of G and M) or 1 degree (dip) or 0.4 degree (angle diff.)
   * The threshold can be set on the Cavway
   * @param errbytes   error info bytes (9 bytes)
   * @return error string - empty if no error above threshold
   */
  private String parseErrInfo(byte[] errbytes)
  {
    // if ( LOG ) {
    //   StringBuilder sb = new StringBuilder();
    //   for ( byte b : errbytes ) sb.append( String.format(" %02x", b ) );
    //   TDLog.v( TAG + "parse error info - length " + errbytes.length + sb.toString() );
    // }

    //string error_type = "";
    if ( errbytes[0] == 0xFF ) {
      return ""; // No error
    }
    // TDLog.v("ERROR " + ((errbytes[0]>>7)&1) + " " + ((errbytes[0]>>6)&1) + " " + ((errbytes[0]>>5)&1) + " " + ((errbytes[0]>>4)&1) + " len " + errbytes.length );
    StringBuilder res = new StringBuilder();
    int cnt = 0; // error count
    int idx = 0; // index in errbytes
    if ( ( ( (errbytes[0] >> 7) & 0x1 ) == 0x00 ) /* && (4 * cnt + 4 < 9 ) */ ) { // absG error
      float g1 = MemoryOctet.toInt(errbytes[idx + 2], errbytes[idx + 1]) / ABSSCALE;
      float g2 = MemoryOctet.toInt(errbytes[idx + 4], errbytes[idx + 3]) / ABSSCALE;
      // TDLog.v("G " + cnt + ": " + errbytes[idx + 1] + " " + errbytes[idx + 2] + " " + errbytes[idx + 3] + " " + errbytes[idx + 4] + " = " + g1 + " " + g2 );
      cnt ++ ;
      idx += 4;
        g1 = (g1 - 1)*100;
        g2 = (g2 - 1)*100;
        if ( cnt == 1 ) res.append( "E: " );
      if ( Math.abs(g1) >= TDSetting.mCvwyAbs ) {
        res.append( String.format(Locale.US, "G1 %.1f ", g1 ) );
      }
        if ( Math.abs(g2) >= TDSetting.mCvwyAbs ) {
        res.append( String.format(Locale.US, "G2 %.1f ", g2 ) );
      }
      // if (cnt == 2) return res.toString();
    }
    if ( ( ( (errbytes[0] >> 6) & 0x1) == 0x00 ) /* && (4 * cnt + 4 < 9 ) */ ) {  // absM error
      float m1 = MemoryOctet.toInt(errbytes[idx + 2], errbytes[idx + 1]) / ABSSCALE;
      float m2 = MemoryOctet.toInt(errbytes[idx + 4], errbytes[idx + 3]) / ABSSCALE;
      // TDLog.v("M " + cnt + ": " + errbytes[idx + 1] + " " + errbytes[idx + 2] + " " + errbytes[idx + 3] + " " + errbytes[idx + 4] + " = " + m1 + " " + m2 );
      cnt++;
      idx += 4;
        m1 = (m1 - 1)*100;
        m2 = (m2 - 1)*100;
        if ( cnt == 1 ) res.append( "E: " );
      if ( Math.abs(m1) >= TDSetting.mCvwyAbs ) {
        res.append( String.format(Locale.US, "M1 %.1f ", m1 ) );
      }
      if ( Math.abs(m2) >= TDSetting.mCvwyAbs ) {
        res.append( String.format(Locale.US, "M2 %.1f ", m2 ) );
      }
      if (cnt == 2) return res.toString();
    }

    if ( ( ( (errbytes[0] >> 5) & 0x1 ) == 0x00 ) && (4 * cnt + 4 < 9 ) ) {  // dip error
      float d1 = MemoryOctet.toInt(errbytes[idx + 2], errbytes[idx + 1]) * ANGLESCALE;
      float d2 = MemoryOctet.toInt(errbytes[idx + 4], errbytes[idx + 3]) * ANGLESCALE;
      // TDLog.v("D " + cnt + ": " + errbytes[idx + 1] + " " + errbytes[idx + 2] + " " + errbytes[idx + 3] + " " + errbytes[idx + 4] + " = " + d1 + " " + d2 );
      cnt++;
      idx += 4;
      if ( cnt == 1 ) res.append( "E: " );
      if ( d1 > 180 ) d1 -= 360f;      //The 2 bytes should be negative here
      if ( d2 > 180 ) d2 -= 360f;      //The 2 bytes should be negative here
      if ( Math.abs(d1) > TDSetting.mCvwyDip ) {
        res.append( String.format(Locale.US, "D1 %.1f", d1 ) );
      }
      if ( Math.abs(d2) > TDSetting.mCvwyDip ) {
        res.append( String.format(Locale.US, "D2 %.1f ", d2 ) );
      }
      if (cnt == 2) return res.toString();
    }

    if ( ( ( (errbytes[0] >> 4) & 0x1 ) == 0x00 ) && (4 * cnt + 2 < 9 ) ) { // angle error
      float a1 = MemoryOctet.toInt(errbytes[idx + 2], errbytes[idx + 1]) * ANGLESCALE;
      // TDLog.v("A " + cnt + ": " + errbytes[idx + 1] + " " + errbytes[idx + 2] + " = " + a1 );
      cnt++;
      // idx += 2;
      if ( Math.abs(a1) > TDSetting.mCvwyAngle ) {
        if ( cnt == 1 ) res.append( "E: " );
        res.append( String.format(Locale.US, "A %.1f ", a1) );
        // if (cnt == 2) return res.toString();
      }
    }
    return res.toString();
  }

  /** process a data array
   * @param databuf  input data array, 
   *        length is 16 for shot data, otherwise is a command reply
   *                   5 for flash checksum (0x3b)
   *                   3 for hw signature (0x3c)
   *        offset  0 is command: it can be 0x3a 0x3b 0x3c 0x3d 0x3e
   *        offsets 1,2 contain address (0x3d 0x3e), reply (0x3c)
   *        offset  3 payload length (0x3d 0x3e)
   * @return packet type 
   * @note the returned packet type is used to set CavwayComm.mPacketType, but so far this is not much used
   */
  public int packetProcess( byte[] databuf )
  {
    if ( databuf.length == 0 ) {
      TDLog.e( TAG + "handle packet: 0-length data");
      return PACKET_NONE;
    }
    if ( LOG ) TDLog.v( TAG + " packet byte[0] " + String.format("%02x", databuf[0] ) + " " + String.format("%02x", databuf[1] ) );
    // scan mode   01 bf 1011.1111
    // normal mode 01 ff 1111.1111
    if ( (   databuf[0] == MemoryOctet.BYTE_PACKET_DATA
          || databuf[0] == MemoryOctet.BYTE_PACKET_G
          || ((databuf[0] & MemoryOctet.BYTE_PACKET_OVER_BAND) == 0 )
         ) && databuf.length ==  CavwayData.SIZE  ) { // shot / calib data
      if ( mComm.isDownloading() ) {
        mTime = TDUtil.getSeconds(); // not necesary because mTime is set by handleCavwayPacket
        for ( int kk=0; kk< CavwayData.SIZE ; ++kk ) {
          if ( mPacketBytes[kk] != databuf[kk] ) { // new packet data: send ack depends on handling packets
            // CavwayData packet = new CavwayData( 0 );
            // packet.setDate( packetdata );
            // int res = handleCavwayPacket( packet );
            System.arraycopy( databuf, 0, mPacketBytes, 0,  CavwayData.SIZE  );
            int res = handleCavwayPacket(mPacketBytes);
            if ( res != PACKET_NONE) {
              // mComm.sendCommand( packet.getData(1) | 0x55);
              mComm.sendCommand(mPacketBytes[1] | 0x55);
              if ( res == DataType.PACKET_DATA ) {
                // boolean is_scan = (mPacketBytes[1] & 0x40) == 0;
                int scan_bit = ( ( mPacketBytes[1] ^ 0x60 ) >> 5 ) & 0x03;  // 11 start-scan, 10 continue-scan, 0 not scan
                mComm.handleCavwayPacket(res, mLister, 0, mComment, scan_bit );
                return PACKET_MEASURE_DATA; // with ( PACKET_MEASURE_DATA | databuf[0]) shots would be distinguished from calib
              } else if (  res == DataType.PACKET_G ) {
                mComm.handleCavwayPacket(res, mLister, 0, mComment, 0 );
                return PACKET_CALIB_DATA; 
              } else if (  res == DataType.PACKET_OOB ) {
                TDLog.t( TAG + "out-of-band packet");
                return PACKET_OOB;
              } else {
                return PACKET_ERROR;
              }
            } else {
              return PACKET_ERROR; // break for loop
            }
          }
        }
      // } else if ( mComm.isReadingMemory() ) {
      //   TDLog.v( TAG + "handle memory read");
      //   mComm.handleOneMemory( mPacketBytes );
      } else {
        TDLog.t( TAG + "not downloading ???");
        return PACKET_NONE;
      }
    } else { // command packet
      byte command = databuf[0];
      if ( command == MemoryOctet.BYTE_PACKET_3D || command == MemoryOctet.BYTE_PACKET_3E ) { // 0x3d or 0x3e
        int addr = (databuf[2] << 8 | (databuf[1] & 0xff)) & 0xFFFF;
        int len = databuf[3];
        if ( LOG ) TDLog.v( TAG + "command packet " + command + " length " + len );
        mRepliedData = new byte[len];
        for (int i = 0; i < len; i++)
          mRepliedData[i] = databuf[i + 4];
        if ( addr == CavwayDetails.FIRMWARE_ADDRESS ) {
          mFirmVer = Integer.toString(databuf[4]) + "." + Integer.toString(databuf[5]) + "." + Integer.toString(databuf[6]);
          if ( LOG )TDLog.v( TAG + "fw v. " + mFirmVer );
          return PACKET_INFO_FIRMWARE;
        } else if ( addr == CavwayDetails.HARDWARE_ADDRESS ) {
          float HardVer = ((float) databuf[4]) / 10;
          mHardVer = Float.toString(HardVer);
          if ( LOG ) TDLog.v( TAG + "hw v. " + mHardVer );
          return PACKET_INFO_HARDWARE;
        } else if ( addr == CavwayDetails.TIMESTAMP_ADDRESS ) {
          // TDLog.v(String.format(Locale.US, "Reply %d %d %d %d %02x %02x %02x %02x", 
          //   databuf[4], databuf[5], databuf[6], databuf[7], databuf[4], databuf[5], databuf[6], databuf[7] ) );
          mTimeStamp = MemoryData.toLong( databuf[7], databuf[6], databuf[5], databuf[4]); // seconds since the epoch
          if ( LOG ) TDLog.v( TAG + "time " + mTimeStamp );
          mComm.setHasInfo();
          System.arraycopy( databuf, 4, mRepliedData, 0, 4 );
          mComm.mHasWritten = true;
          return PACKET_INFO_TIMESTAMP;
        } else if ( command == MemoryOctet.BYTE_PACKET_3D ) { // 0x3d
          if ( LOG ) TDLog.v(String.format(Locale.US, "PROTO Reply to 0x3d: %d %d %d %d %02x %02x %02x %02x", 
                             databuf[4], databuf[5], databuf[6], databuf[7], databuf[4], databuf[5], databuf[6], databuf[7] ) );
          if ( mComm.isReadingMemory() ) {
            if ( LOG ) TDLog.v( TAG + "handle memory read");
            System.arraycopy( databuf, 4, mPacketBytes, 0,  CavwayData.SIZE  );
            mComm.handleOneMemory( mPacketBytes );
          }
          // if(addr < 0x8000 && len == 64)  //dump memory
          //   handleCavwayPacket(mRepliedData);
          return PACKET_REPLY;
        } else if ( command == MemoryOctet.BYTE_PACKET_3E ) { // 0x3e
          // if ( LOG ) TDLog.v( TAG + "write reply (3E)");
          if ( LOG ) TDLog.v(String.format(Locale.US, "PROTO Reply to 0x3e: %d %d %d %d %02x %02x %02x %02x", 
                             databuf[4], databuf[5], databuf[6], databuf[7], databuf[4], databuf[5], databuf[6], databuf[7] ) );
          System.arraycopy( databuf, 4, mRepliedData, 0, 4 );
          mComm.mHasWritten = true;
          return PACKET_WRITE_REPLY;
        // } else {
        //   return PACKET_ERROR;
        }
      // } else if ( command == MemoryOctet.BYTE_PACKET_HW_CODE ) { // 0x3c: signature: hardware ver. - 0x3d 0x3e only works in App mode not in the bootloader mode.
      //   // 0x3a 0x3b 0x3c are commands work in bootloader mode
      //   if ( LOG ) TDLog.v( TAG + "hw code (3C) (signature) length " + databuf.length );
      //   if ( databuf.length == 3 ) { 
      //     mRepliedData[0] = databuf[1];
      //     mRepliedData[1] = databuf[2];
      //     return PACKET_SIGNATURE;
      //   }
      // } else if ( databuf[0] == MemoryOctet.BYTE_PACKET_FW_WRITE ) { // 0x3b
      //   if ( LOG ) TDLog.v( TAG + "fw write (3B) (checksum) length " + databuf.length );
      //   if ( databuf.length == 6 ) {
      //     mFwOpReturnCode = databuf[3];
      //     mCheckCRC = ((databuf[5] << 8) | (databuf[4] & 0xff)) & 0xffff;
      //     return PACKET_FLASH_CHECKSUM;
      //   }
      // } else if ( command == MemoryOctet.BYTE_PACKET_FW_READ && (databuf.length == 131 || databuf.length == 133)) {   // 0x3a: 3 headers + 128 payloadsda
      //   if ( LOG) TDLog.v( TAG + "fw read (3B) databuffer length " + databuf.length );
      //   if ( databuf[2] == 0x00 ) {        // firmware first packet (MTU=247)
      //     for ( int i=3; i<131; i++) mFlashBytes[i-3] = databuf[i]; // databuf is copied from offset 3
      //     return PACKET_FLASH_BYTES_1;
      //   } else if ( databuf[2] == 0x01 && databuf.length == 133) {   // firmware second packet, with 2 bytes CRC at the end
      //     for ( int i=3; i<131; i++) mFlashBytes[i+128-3] = databuf[i];
      //     mCheckCRC = ((databuf[132] << 8) | (databuf[131] & 0xff)) & 0xffff;
      //     return PACKET_FLASH_BYTES_2;
      //   // } else {
      //   //   // TDLog.t("Cavway ...");
      //   //   return PACKET_ERROR;
      //   }
      } else {
        TDLog.v( TAG + "handle packet - command " + command );
      }
    }
    return PACKET_ERROR;
  }

}
