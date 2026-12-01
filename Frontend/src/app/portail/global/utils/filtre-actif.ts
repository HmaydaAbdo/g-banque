/**
 * Vrai si au moins un filtre d'une barre de filtres est renseigné (texte non vide, nombre, date, sélection ou liste non
 * vide). Sert à n'afficher le bouton « Réinitialiser » que lorsqu'un filtre est posé (référence UI/UX ERP RH).
 */
export function filtreActif(valeurs: Record<string, unknown>): boolean {
  return Object.values(valeurs).some(v =>
    v !== null && v !== undefined && v !== '' && !(Array.isArray(v) && v.length === 0));
}
