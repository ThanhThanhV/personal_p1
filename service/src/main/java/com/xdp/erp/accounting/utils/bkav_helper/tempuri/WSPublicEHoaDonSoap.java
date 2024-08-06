/**
 * WSPublicEHoaDonSoap.java
 *
 * This file was auto-generated from WSDL
 * by the Apache Axis 1.4 Apr 22, 2006 (06:55:48 PDT) WSDL2Java emitter.
 */

package com.xdp.erp.accounting.utils.bkav_helper.tempuri;

public interface WSPublicEHoaDonSoap extends java.rmi.Remote {
    public String execCommand(String partnerGUID, String commandData) throws java.rmi.RemoteException;
    public String executeCommand(String partnerGUID, String encryptedCommandData) throws java.rmi.RemoteException;
}
