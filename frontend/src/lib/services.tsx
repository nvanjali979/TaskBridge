import ChairOutlined from '@mui/icons-material/ChairOutlined'
import CleaningServicesOutlined from '@mui/icons-material/CleaningServicesOutlined'
import ElectricalServicesOutlined from '@mui/icons-material/ElectricalServicesOutlined'
import FormatPaintOutlined from '@mui/icons-material/FormatPaintOutlined'
import LocalFireDepartmentOutlined from '@mui/icons-material/LocalFireDepartmentOutlined'
import LocalLaundryServiceOutlined from '@mui/icons-material/LocalLaundryServiceOutlined'
import PestControlOutlined from '@mui/icons-material/PestControlOutlined'
import PlumbingOutlined from '@mui/icons-material/PlumbingOutlined'
import YardOutlined from '@mui/icons-material/YardOutlined'
import type { SvgIconComponent } from '@mui/icons-material'

export type ServiceCode =
  | 'BOILER'
  | 'PLUMBING'
  | 'ELECTRICAL'
  | 'CLEANING_HOUSE'
  | 'CLEANING_GARDEN'
  | 'PAINTING'
  | 'APPLIANCE'
  | 'PEST_CONTROL'
  | 'FURNITURE_ASSEMBLY'

export interface ServiceInfo {
  code: ServiceCode
  name: string
  description: string
  icon: SvgIconComponent
}

/**
 * Display metadata for each service category. Names, prices and durations will come from the
 * catalogue API in MVP step 2; icons stay here, keyed by category code.
 */
export const SERVICES: ServiceInfo[] = [
  { code: 'PLUMBING', name: 'Plumbing', description: 'Leaks, taps, toilets, drains and pipework.', icon: PlumbingOutlined },
  { code: 'ELECTRICAL', name: 'Electrical repairs', description: 'Sockets, lighting, switches and fault finding.', icon: ElectricalServicesOutlined },
  { code: 'BOILER', name: 'Boiler maintenance', description: 'Annual servicing and repairs by certified engineers.', icon: LocalFireDepartmentOutlined },
  { code: 'CLEANING_HOUSE', name: 'House cleaning', description: 'Regular, one-off and end-of-tenancy cleaning.', icon: CleaningServicesOutlined },
  { code: 'CLEANING_GARDEN', name: 'Garden cleaning', description: 'Weeding, leaf clearing, hedges and tidy-ups.', icon: YardOutlined },
  { code: 'PAINTING', name: 'Painting', description: 'Interior and exterior walls, ceilings and woodwork.', icon: FormatPaintOutlined },
  { code: 'APPLIANCE', name: 'Appliance repair', description: 'Washing machines, dryers, ovens and fridges.', icon: LocalLaundryServiceOutlined },
  { code: 'PEST_CONTROL', name: 'Pest control', description: 'Mice, rats, wasps, ants and other pests.', icon: PestControlOutlined },
  { code: 'FURNITURE_ASSEMBLY', name: 'Furniture assembly', description: 'Flat-pack wardrobes, beds, desks and more.', icon: ChairOutlined },
]
