package staport.finance.gBanque.prelevements.dtos;

import staport.finance.gBanque.prefinancement.enums.Status;

import java.math.BigDecimal;
import java.time.LocalDate;

public class PrelevementSearchDto {

    private Long banqueId;
    private String libelle;
    private BigDecimal montant;
    private Status status;
    private LocalDate dateEmissionFrom;
    private LocalDate dateEmissionTo;

    public Long getBanqueId() {
        return banqueId;
    }

    public void setBanqueId(Long banqueId) {
        this.banqueId = banqueId;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDate getDateEmissionFrom() {
        return dateEmissionFrom;
    }

    public void setDateEmissionFrom(LocalDate dateEmissionFrom) {
        this.dateEmissionFrom = dateEmissionFrom;
    }

    public LocalDate getDateEmissionTo() {
        return dateEmissionTo;
    }

    public void setDateEmissionTo(LocalDate dateEmissionTo) {
        this.dateEmissionTo = dateEmissionTo;
    }

    @Override
    public String toString() {
        return "PrelevementSearchDto{" +
                "banqueId=" + banqueId +
                ", libelle='" + libelle + '\'' +
                ", montant=" + montant +
                ", status=" + status +
                ", dateEmissionFrom=" + dateEmissionFrom +
                ", dateEmissionTo=" + dateEmissionTo +
                '}';
    }
}
