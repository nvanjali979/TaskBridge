import { PageHeader } from '../../components/PageHeader'
import { ServiceGrid } from '../../components/ServiceGrid'

export function ServicePickerPage() {
  return (
    <>
      <PageHeader title="What do you need help with?" subtitle="Choose a service to get started. Prices include BTW." />
      <ServiceGrid />
    </>
  )
}
