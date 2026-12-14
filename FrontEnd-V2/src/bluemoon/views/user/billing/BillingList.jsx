import { Card } from '@/components/ui/card';
import { Table, Tbody, Td, Text, Th, Thead, Tr } from '@/bluemoon/ui';

// The same columns and actions drive both presentations. CSS keeps the inactive
// presentation out of the layout and accessibility tree at every breakpoint.
export function BillingList({ rows, columns, empty }) {
  if (!rows.length) return <Text color="gray.500" py={6} textAlign="center">{empty}</Text>;

  return <>
    <div className="bm-billing-table">
      <Table size="sm">
        <Thead><Tr>{columns.map(({ key, label, numeric }) =>
          <Th key={key} scope="col" isNumeric={numeric}>{label}</Th>)}</Tr></Thead>
        <Tbody>{rows.map((row) => <Tr key={row.id}>
          {columns.map(({ key, render, numeric }) =>
            <Td key={key} isNumeric={numeric}>{render(row)}</Td>)}
        </Tr>)}</Tbody>
      </Table>
    </div>
    <div className="bm-billing-cards">
      {rows.map((row) => <Card key={row.id} className="gap-0 p-3">
        <dl className="grid gap-2">
          {columns.map(({ key, label, render }) => <div key={key} className="min-w-0">
            <dt className="text-xs text-muted-foreground">{label}</dt>
            <dd className="text-sm wrap-anywhere">{render(row)}</dd>
          </div>)}
        </dl>
      </Card>)}
    </div>
  </>;
}
