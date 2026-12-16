import { createTheme } from '@mui/material/styles'

/**
 * Durum renkleri sabittir ve yalnızca durum için kullanılır (sağlıklı / uyarı /
 * ciddi / kritik). Ekranda her zaman ikon + yazı ile birlikte gösterilir;
 * anlam hiçbir yerde yalnızca renge bırakılmaz.
 */
export const statusColors = {
  good: '#0aac23',
  warning: '#fbb315',
  serious: '#f18a59',
  critical: '#dc3c3d',
}

// Grafiklerde tek seri rengi (açık / koyu tema için ayrı adım)
export const seriesColor = { light: '#257de0', dark: '#338ced' }

const fontFamily = 'Roboto, system-ui, -apple-system, "Segoe UI", sans-serif'

const theme = createTheme({
  cssVariables: { colorSchemeSelector: 'data-color-scheme' },
  colorSchemes: {
    light: {
      palette: {
        primary: { main: '#2370cd' },
        success: { main: '#0a8a1f' },
        warning: { main: '#e09a00' },
        error: { main: '#c8302f' },
        background: { default: '#f6f7f9', paper: '#ffffff' },
      },
    },
    dark: {
      palette: {
        primary: { main: '#519ced' },
        success: { main: '#53c556' },
        warning: { main: '#fbb315' },
        error: { main: '#eb6263' },
        background: { default: '#0b0b0b', paper: '#191919' },
      },
    },
  },
  shape: { borderRadius: 8 },
  typography: {
    fontFamily,
    h4: { fontWeight: 600, fontSize: '1.6rem' },
    h5: { fontWeight: 600 },
    h6: { fontWeight: 600, fontSize: '1.05rem' },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  components: {
    MuiCard: {
      defaultProps: { variant: 'outlined' },
    },
    MuiPaper: {
      defaultProps: { elevation: 0 },
    },
    MuiTableCell: {
      styleOverrides: {
        head: { fontWeight: 600, whiteSpace: 'nowrap' },
        // Sayısal sütunlar alt alta hizalansın
        root: { fontVariantNumeric: 'tabular-nums' },
      },
    },
    MuiChip: {
      styleOverrides: { root: { fontWeight: 600 } },
    },
  },
})

export default theme
