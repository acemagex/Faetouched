import { StrictMode, useEffect } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from '@tanstack/react-router'
import { usePackStore } from '@/lib/data'
import { useTheme } from '@/lib/theme'
import { router } from '@/router'
import { TooltipProvider } from '@/components/ui/tooltip'
import { Button } from '@/components/ui/button'
import { ErrorState, Loading } from '@/components/states'
import './index.css'

/** Shows the tabs once the data has loaded and validated. */
function App() {
  const { pack, error, load } = usePackStore()
  useEffect(load, [load])
  if (error)
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState title="The data didn't load" message={error} />
        <Button variant="outline" size="sm" className="mt-3" onClick={() => (usePackStore.setState({ error: undefined }), load())}>
          Try again
        </Button>
      </div>
    )
  if (!pack)
    return (
      <div className="grid h-dvh place-items-center">
        <Loading>Loading the pack data…</Loading>
      </div>
    )
  return (
    <TooltipProvider>
      <RouterProvider router={router} />
    </TooltipProvider>
  )
}

useTheme.getState() // applies the remembered theme before the first paint
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
