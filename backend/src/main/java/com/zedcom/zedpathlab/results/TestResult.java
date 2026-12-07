package com.zedcom.zedpathlab.results;
import jakarta.persistence.*;import java.math.BigDecimal;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="test_result")
public class TestResult{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="order_item_id",nullable=false) private UUID orderItemId;
 @Column(name="analyte_code",nullable=false) private String analyteCode;
 @Column(name="analyte_name",nullable=false) private String analyteName;
 @Column(name="value_text") private String valueText;
 @Column(name="value_numeric",precision=18,scale=6) private BigDecimal valueNumeric;
 @Column(length=40) private String unit;
 @Column(name="reference_range",length=120) private String referenceRange;
 @Column(name="abnormal_flag",length=20) private String abnormalFlag;
 @Column(name="entered_by") private UUID enteredBy;
 @Column(name="entered_at",nullable=false) private Instant enteredAt=Instant.now();
 protected TestResult(){}
 public TestResult(UUID item,String code,String name,String text,BigDecimal numeric,String unit,String range,String flag,UUID actor){orderItemId=item;analyteCode=code;analyteName=name;valueText=text;valueNumeric=numeric;this.unit=unit;referenceRange=range;abnormalFlag=flag;enteredBy=actor;}
 public UUID getId(){return id;}public UUID getOrderItemId(){return orderItemId;}public String getAnalyteCode(){return analyteCode;}public String getAnalyteName(){return analyteName;}public String getValueText(){return valueText;}public BigDecimal getValueNumeric(){return valueNumeric;}public String getUnit(){return unit;}public String getReferenceRange(){return referenceRange;}public String getAbnormalFlag(){return abnormalFlag;}public UUID getEnteredBy(){return enteredBy;}public Instant getEnteredAt(){return enteredAt;}
}