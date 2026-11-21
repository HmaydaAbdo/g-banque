package staport.finance.gBanque.fraisBancaires.arreteCompte.dtos;

/** Résultat d'un rattrapage : frais créés et frais déjà présents (ignorés). */
public record FraisArreteCompteGenerationResultDto(int generes, int dejaPresents) {}
