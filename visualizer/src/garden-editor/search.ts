import { z } from 'zod'

/** The Garden tab's part of the URL. */
export const gardenSearch = z.object({
  /** The open plant, by its file's name. */
  plant: z.string().optional(),
})
export type GardenSearch = z.infer<typeof gardenSearch>
