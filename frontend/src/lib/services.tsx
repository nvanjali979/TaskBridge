import ChairOutlined from '@mui/icons-material/ChairOutlined'
import CleaningServicesOutlined from '@mui/icons-material/CleaningServicesOutlined'
import ElectricalServicesOutlined from '@mui/icons-material/ElectricalServicesOutlined'
import FormatPaintOutlined from '@mui/icons-material/FormatPaintOutlined'
import HandymanOutlined from '@mui/icons-material/HandymanOutlined'
import LocalFireDepartmentOutlined from '@mui/icons-material/LocalFireDepartmentOutlined'
import LocalLaundryServiceOutlined from '@mui/icons-material/LocalLaundryServiceOutlined'
import PestControlOutlined from '@mui/icons-material/PestControlOutlined'
import PlumbingOutlined from '@mui/icons-material/PlumbingOutlined'
import YardOutlined from '@mui/icons-material/YardOutlined'
import type { SvgIconComponent } from '@mui/icons-material'
import type { SvgIconProps } from '@mui/material/SvgIcon'
import { createElement } from 'react'

/** Icons per service category code. Names, descriptions and prices come from the API. */
const SERVICE_ICONS: Record<string, SvgIconComponent> = {
  PLUMBING: PlumbingOutlined,
  ELECTRICAL: ElectricalServicesOutlined,
  BOILER: LocalFireDepartmentOutlined,
  CLEANING_HOUSE: CleaningServicesOutlined,
  CLEANING_GARDEN: YardOutlined,
  PAINTING: FormatPaintOutlined,
  APPLIANCE: LocalLaundryServiceOutlined,
  PEST_CONTROL: PestControlOutlined,
  FURNITURE_ASSEMBLY: ChairOutlined,
}

export function ServiceIcon({ code, ...props }: { code: string } & SvgIconProps) {
  return createElement(SERVICE_ICONS[code] ?? HandymanOutlined, props)
}
