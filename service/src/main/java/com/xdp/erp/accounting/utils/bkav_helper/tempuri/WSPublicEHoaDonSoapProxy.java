package com.xdp.erp.accounting.utils.bkav_helper.tempuri;

public class WSPublicEHoaDonSoapProxy implements WSPublicEHoaDonSoap {
  private String _endpoint = null;
  private WSPublicEHoaDonSoap wSPublicEHoaDonSoap = null;
  
  public WSPublicEHoaDonSoapProxy() {
    _initWSPublicEHoaDonSoapProxy();
  }
  
  public WSPublicEHoaDonSoapProxy(String endpoint) {
    _endpoint = endpoint;
    _initWSPublicEHoaDonSoapProxy();
  }
  
  private void _initWSPublicEHoaDonSoapProxy() {
    try {
      wSPublicEHoaDonSoap = (new WSPublicEHoaDonLocator()).getWSPublicEHoaDonSoap();
      if (wSPublicEHoaDonSoap != null) {
        if (_endpoint != null)
          ((javax.xml.rpc.Stub)wSPublicEHoaDonSoap)._setProperty("javax.xml.rpc.service.endpoint.address", _endpoint);
        else
          _endpoint = (String)((javax.xml.rpc.Stub)wSPublicEHoaDonSoap)._getProperty("javax.xml.rpc.service.endpoint.address");
      }
      
    }
    catch (javax.xml.rpc.ServiceException serviceException) {}
  }
  
  public String getEndpoint() {
    return _endpoint;
  }
  
  public void setEndpoint(String endpoint) {
    _endpoint = endpoint;
    if (wSPublicEHoaDonSoap != null)
      ((javax.xml.rpc.Stub)wSPublicEHoaDonSoap)._setProperty("javax.xml.rpc.service.endpoint.address", _endpoint);
    
  }
  
  public WSPublicEHoaDonSoap getWSPublicEHoaDonSoap() {
    if (wSPublicEHoaDonSoap == null)
      _initWSPublicEHoaDonSoapProxy();
    return wSPublicEHoaDonSoap;
  }
  
  public String execCommand(String partnerGUID, String commandData) throws java.rmi.RemoteException{
    if (wSPublicEHoaDonSoap == null)
      _initWSPublicEHoaDonSoapProxy();
    return wSPublicEHoaDonSoap.execCommand(partnerGUID, commandData);
  }
  
  public String executeCommand(String partnerGUID, String encryptedCommandData) throws java.rmi.RemoteException{
    if (wSPublicEHoaDonSoap == null)
      _initWSPublicEHoaDonSoapProxy();
    return wSPublicEHoaDonSoap.executeCommand(partnerGUID, encryptedCommandData);
  }
  
  
}