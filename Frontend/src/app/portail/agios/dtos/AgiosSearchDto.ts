import {Status} from "../../prefinancements/enums/Status";
import { TypeAgios } from "../enums/TypeAgios";

export interface AgiosSearchDto {
  banqueId?: number;
  libelle?: string;
  status?: Status;
  dateEmissionDebut?: Date;
  dateEmissionFin?: Date;
  dateOperationDebut?: Date;
  dateOperationFin?: Date;
  dateValeurDebut?: Date;
  dateValeurFin?: Date;
  /** Marché : ses agios, et la fusion qui en contient un (GBAN-93). */
  marcheId?: number;
  /** Type d'agios ; une fusion répond par son propre type. */
  typeAgios?: TypeAgios;
}
