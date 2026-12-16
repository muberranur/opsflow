import CheckCircleRounded from '@mui/icons-material/CheckCircleRounded'
import WarningRounded from '@mui/icons-material/WarningRounded'
import ErrorRounded from '@mui/icons-material/ErrorRounded'
import ReportRounded from '@mui/icons-material/ReportRounded'
import HelpOutlineRounded from '@mui/icons-material/HelpOutlineRounded'
import InfoRounded from '@mui/icons-material/InfoRounded'
import { statusColors } from '../theme'

// Durum tonu -> renk + ikon. Renk tek başına anlam taşımaz; ikon ve yazıyla birlikte kullanılır.
export const toneStyles = {
  good: { color: statusColors.good, Icon: CheckCircleRounded },
  warning: { color: statusColors.warning, Icon: WarningRounded },
  serious: { color: statusColors.serious, Icon: ErrorRounded },
  critical: { color: statusColors.critical, Icon: ReportRounded },
  info: { color: '#257de0', Icon: InfoRounded },
  neutral: { color: '#8a8a8a', Icon: HelpOutlineRounded },
}
