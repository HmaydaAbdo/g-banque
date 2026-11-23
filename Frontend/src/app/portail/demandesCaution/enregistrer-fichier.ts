/** Propose au navigateur d'enregistrer un fichier reçu du serveur sous le nom donné. */
export function enregistrerFichier(contenu: Blob, nom: string): void {
  const lien = document.createElement('a');
  lien.href = URL.createObjectURL(contenu);
  lien.download = nom;
  lien.click();
  URL.revokeObjectURL(lien.href);
}
