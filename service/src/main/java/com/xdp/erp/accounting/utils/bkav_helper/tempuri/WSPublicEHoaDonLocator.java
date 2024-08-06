/**
 * WSPublicEHoaDonLocator.java
 *
 * This file was auto-generated from WSDL
 * by the Apache Axis 1.4 Apr 22, 2006 (06:55:48 PDT) WSDL2Java emitter.
 */

package com.xdp.erp.accounting.utils.bkav_helper.tempuri;

public class WSPublicEHoaDonLocator extends org.apache.axis.client.Service implements WSPublicEHoaDon {

    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	public WSPublicEHoaDonLocator() {
    }


    public WSPublicEHoaDonLocator(org.apache.axis.EngineConfiguration config) {
        super(config);
    }

    public WSPublicEHoaDonLocator(String wsdlLoc, javax.xml.namespace.QName sName) throws javax.xml.rpc.ServiceException {
        super(wsdlLoc, sName);
    }

    // Use to get a proxy class for WSPublicEHoaDonSoap
    private String WSPublicEHoaDonSoap_address = "https://wsdemo.ehoadon.vn/WSPublicEHoaDon.asmx";

    public String getWSPublicEHoaDonSoapAddress() {
        return WSPublicEHoaDonSoap_address;
    }

    // The WSDD service name defaults to the port name.
    private String WSPublicEHoaDonSoapWSDDServiceName = "WSPublicEHoaDonSoap";

    public String getWSPublicEHoaDonSoapWSDDServiceName() {
        return WSPublicEHoaDonSoapWSDDServiceName;
    }

    public void setWSPublicEHoaDonSoapWSDDServiceName(String name) {
        WSPublicEHoaDonSoapWSDDServiceName = name;
    }

    public WSPublicEHoaDonSoap getWSPublicEHoaDonSoap() throws javax.xml.rpc.ServiceException {
       java.net.URL endpoint;
        try {
            endpoint = new java.net.URL(WSPublicEHoaDonSoap_address);
        }
        catch (java.net.MalformedURLException e) {
            throw new javax.xml.rpc.ServiceException(e);
        }
        return getWSPublicEHoaDonSoap(endpoint);
    }

    public WSPublicEHoaDonSoap getWSPublicEHoaDonSoap(java.net.URL portAddress) throws javax.xml.rpc.ServiceException {
        try {
            WSPublicEHoaDonSoapStub _stub = new WSPublicEHoaDonSoapStub(portAddress, this);
            _stub.setPortName(getWSPublicEHoaDonSoapWSDDServiceName());
            return _stub;
        }
        catch (org.apache.axis.AxisFault e) {
            return null;
        }
    }

    public void setWSPublicEHoaDonSoapEndpointAddress(String address) {
        WSPublicEHoaDonSoap_address = address;
    }

    /**
     * For the given interface, get the stub implementation.
     * If this service has no port for the given interface,
     * then ServiceException is thrown.
     */
    public java.rmi.Remote getPort(Class serviceEndpointInterface) throws javax.xml.rpc.ServiceException {
        try {
            if (WSPublicEHoaDonSoap.class.isAssignableFrom(serviceEndpointInterface)) {
                WSPublicEHoaDonSoapStub _stub = new WSPublicEHoaDonSoapStub(new java.net.URL(WSPublicEHoaDonSoap_address), this);
                _stub.setPortName(getWSPublicEHoaDonSoapWSDDServiceName());
                return _stub;
            }
        }
        catch (Throwable t) {
            throw new javax.xml.rpc.ServiceException(t);
        }
        throw new javax.xml.rpc.ServiceException("There is no stub implementation for the interface:  " + (serviceEndpointInterface == null ? "null" : serviceEndpointInterface.getName()));
    }

    /**
     * For the given interface, get the stub implementation.
     * If this service has no port for the given interface,
     * then ServiceException is thrown.
     */
    public java.rmi.Remote getPort(javax.xml.namespace.QName portName, Class serviceEndpointInterface) throws javax.xml.rpc.ServiceException {
        if (portName == null) {
            return getPort(serviceEndpointInterface);
        }
        String inputPortName = portName.getLocalPart();
        if ("WSPublicEHoaDonSoap".equals(inputPortName)) {
            return getWSPublicEHoaDonSoap();
        }
        else  {
            java.rmi.Remote _stub = getPort(serviceEndpointInterface);
            ((org.apache.axis.client.Stub) _stub).setPortName(portName);
            return _stub;
        }
    }

    public javax.xml.namespace.QName getServiceName() {
        return new javax.xml.namespace.QName("http://tempuri.org/", "WSPublicEHoaDon");
    }

    private java.util.HashSet ports = null;

    public java.util.Iterator getPorts() {
        if (ports == null) {
            ports = new java.util.HashSet();
            ports.add(new javax.xml.namespace.QName("http://tempuri.org/", "WSPublicEHoaDonSoap"));
        }
        return ports.iterator();
    }

    /**
    * Set the endpoint address for the specified port name.
    */
    public void setEndpointAddress(String portName, String address) throws javax.xml.rpc.ServiceException {
        
if ("WSPublicEHoaDonSoap".equals(portName)) {
            setWSPublicEHoaDonSoapEndpointAddress(address);
        }
        else 
{ // Unknown Port Name
            throw new javax.xml.rpc.ServiceException(" Cannot set Endpoint Address for Unknown Port" + portName);
        }
    }

    /**
    * Set the endpoint address for the specified port name.
    */
    public void setEndpointAddress(javax.xml.namespace.QName portName, String address) throws javax.xml.rpc.ServiceException {
        setEndpointAddress(portName.getLocalPart(), address);
    }

}
