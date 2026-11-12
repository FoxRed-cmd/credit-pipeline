package ru.vivt.creditpipeline.decision.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Диапазон скорингового балла и ставка; меняется только Flyway-миграцией. */
@Entity
@Table(schema = "decision", name = "interest_rates")
public class InterestRateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "score_min", nullable = false, unique = true)
    private Integer scoreMin;

    @Column(name = "score_max", nullable = false)
    private Integer scoreMax;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    protected InterestRateEntity() {}

    public Integer getScoreMin() {
        return scoreMin;
    }

    public Integer getScoreMax() {
        return scoreMax;
    }

    public BigDecimal getRate() {
        return rate;
    }
}
