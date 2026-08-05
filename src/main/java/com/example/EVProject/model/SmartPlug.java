////package com.example.EVProject.model;
////
////import jakarta.persistence.*;
////import lombok.Getter;
////import lombok.Setter;
////
////@Setter
////@Getter
////@Entity
////@Table(name = "smart_plug")
////public class SmartPlug {
////
////    @Id
////    @Column(name = "id_device")
////    private String idDevice;
////
////    @Column(name = "ceb_serial_no")
////    private String cebSerialNo;
////
////    @Column(name = "maximum_output")
////    private Double maximumOutput;
////
////    @Column(name = "station_id")
////    private Integer stationId;
////
////    @Column(name = "charge_point_model")
////    private String chargePointModel;
////
////    @Column(name = "charge_point_vendor")
////    private String chargePointVendor;
////
////    @Column(name = "firmware_version")
////    private String firmwareVersion;
////
////    @ManyToOne
////    @JoinColumn(name = "station_id", referencedColumnName = "station_id", insertable = false, updatable = false)
////    private ChargingStation chargingStation;
////
////    // getters and setters
////
////    public SmartPlug getStation(SmartPlug station) {
////        return station;
////    }
////}
////
//package com.example.EVProject.model;
//
//import java.time.LocalDateTime;
//
//import jakarta.persistence.*;
//import lombok.Data;
//import lombok.Getter;
//import lombok.Setter;
//
//import lombok.Data;
//import lombok.NoArgsConstructor;
//import lombok.AllArgsConstructor;
//
//import java.time.LocalDateTime;
//
//@Data
//@NoArgsConstructor
//@AllArgsConstructor
//@Entity
//@Table(name = "smart_plug")
//public class SmartPlug {
//
//    @Id
//    @Column(name = "id_device")
//    private String idDevice;
//
//    @Column(name = "ceb_serial_no")
//    private String cebSerialNo;
//
//    @Column(name = "maximum_output")
//    private Double maximumOutput;
//
//    @Column(name = "station_id")
//    private Integer stationId;
//
//    @Column(name = "charge_point_model")
//    private String chargePointModel;
//
//    @Column(name = "charge_point_vendor")
//    private String chargePointVendor;
//
//    @Column(name = "firmware_version")
//    private String firmwareVersion;
//
//    @Column(name = "qr_code_data")
//    private String qrCodeData;
//
//    @Column(name = "qr_code_generated_at")
//    private LocalDateTime qrCodeGeneratedAt;
//
//    @Column(name = "status")
//    private String status;
//
//    @Column(name = "E_ACCOUNT_NUMBER")
//    private String accountNumber;
//
//    @Column(name = "username")
//    private String username;
//
//    @ManyToOne
//    @JoinColumn(name = "station_id", referencedColumnName = "station_id", insertable = false, updatable = false)
//    private ChargingStation chargingStation;
//
//    // incorrect method removed and replaced with correct getter
//    public ChargingStation getStation() {
//        return chargingStation;
//    }
//
//    public String getQrCodeData() {
//        return qrCodeData;
//    }
//
//    public void setQrCodeData(String qrCodeData) {
//        this.qrCodeData = qrCodeData;
//    }
//
//    public LocalDateTime getQrCodeGeneratedAt() {
//        return qrCodeGeneratedAt;
//    }
//
//    public void setQrCodeGeneratedAt(LocalDateTime qrCodeGeneratedAt) {
//        this.qrCodeGeneratedAt = qrCodeGeneratedAt;
//    }
//
//    public String getUsername() {
//        return username;
//    }
//
//    public void setUsername(String username) {
//        this.username = username;
//    }
//
//    public void setIdDevice(String idDevice) {
//    this.idDevice = idDevice;
//    }
//
//    public void setChargePointModel(String chargePointModel) {
//        this.chargePointModel = chargePointModel;
//    }
//}




package com.example.EVProject.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "SMART_PLUG")
public class SmartPlug {

    @Id
    @Column(name = "ID_DEVICE", length = 50)
    private String idDevice;

    @Column(name = "CEB_SERIAL_NO", length = 50)
    private String cebSerialNo;

    @Column(name = "MAXIMUM_OUTPUT")
    private Double maximumOutput;

    @Column(name = "STATION_ID")
    private Integer stationId;

    @Column(name = "CHARGE_POINT_MODEL", length = 100)
    private String chargePointModel;

    @Column(name = "CHARGE_POINT_VENDOR", length = 100)
    private String chargePointVendor;

    @Column(name = "FIRMWARE_VERSION", length = 50)
    private String firmwareVersion;

    @Column(name = "QR_CODE_DATA", columnDefinition = "TEXT")
    private String qrCodeData;

    @Column(name = "QR_CODE_GENERATED_AT")
    private LocalDateTime qrCodeGeneratedAt;

    @Column(name = "STATUS", length = 50)
    private String status;

    @Column(name = "E_ACCOUNT_NUMBER", length = 50)
    private String accountNumber;

    @Column(name = "USERNAME", length = 100)
    private String username;

    @Transient
    private LocalDateTime lastBootNotification;  // ← Make sure this field exists

    @Transient
    private String meterSerialNumber;  // ← Make sure this field exists

    @ManyToOne
    @JoinColumn(
            name = "STATION_ID",
            referencedColumnName = "STATION_ID",
            insertable = false,
            updatable = false
    )
    private ChargingStation chargingStation;

    // ============ GETTERS AND SETTERS ============
    public String getIdDevice() { return idDevice; }
    public void setIdDevice(String idDevice) { this.idDevice = idDevice; }

    public String getCebSerialNo() { return cebSerialNo; }
    public void setCebSerialNo(String cebSerialNo) { this.cebSerialNo = cebSerialNo; }

    public Double getMaximumOutput() { return maximumOutput; }
    public void setMaximumOutput(Double maximumOutput) { this.maximumOutput = maximumOutput; }

    public Integer getStationId() { return stationId; }
    public void setStationId(Integer stationId) { this.stationId = stationId; }

    public String getChargePointModel() { return chargePointModel; }
    public void setChargePointModel(String chargePointModel) { this.chargePointModel = chargePointModel; }

    public String getChargePointVendor() { return chargePointVendor; }
    public void setChargePointVendor(String chargePointVendor) { this.chargePointVendor = chargePointVendor; }

    public String getFirmwareVersion() { return firmwareVersion; }
    public void setFirmwareVersion(String firmwareVersion) { this.firmwareVersion = firmwareVersion; }

    public String getQrCodeData() { return qrCodeData; }
    public void setQrCodeData(String qrCodeData) { this.qrCodeData = qrCodeData; }

    public LocalDateTime getQrCodeGeneratedAt() { return qrCodeGeneratedAt; }
    public void setQrCodeGeneratedAt(LocalDateTime qrCodeGeneratedAt) { this.qrCodeGeneratedAt = qrCodeGeneratedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    // ============ ADD THESE MISSING METHODS ============
    public LocalDateTime getLastBootNotification() { return lastBootNotification; }
    public void setLastBootNotification(LocalDateTime lastBootNotification) {
        this.lastBootNotification = lastBootNotification;
    }

    public String getMeterSerialNumber() { return meterSerialNumber; }
    public void setMeterSerialNumber(String meterSerialNumber) {
        this.meterSerialNumber = meterSerialNumber;
    }

    public ChargingStation getChargingStation() { return chargingStation; }
    public void setChargingStation(ChargingStation chargingStation) {
        this.chargingStation = chargingStation;
    }
}
