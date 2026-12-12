import { useEffect, useState } from 'react';
import SearchableSelect, { householdOptions } from 'components/fields/SearchableSelect';
import { BulkEntryDialog } from 'components/bulk/BulkDialog';
import api from 'services/apiConfig';
import { covers } from './VehicleDialog';
import { businessToday, endpoint, types } from './vehicleDisplay';

function MemberField({ row, value, onChange, error }) {
  const [options, setOptions] = useState([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  useEffect(() => {
    if (!row.householdId) return;
    const request = new AbortController();
    setLoading(true);
    setLoadError('');
    setOptions([]);
    api.get(`${endpoint}/households/${row.householdId}/memberships`, { signal: request.signal })
      .then(({ data }) => { if (!request.signal.aborted) setOptions(data); })
      .catch(() => { if (!request.signal.aborted) setLoadError('Không tải được thành viên của hộ.'); })
      .finally(() => { if (!request.signal.aborted) setLoading(false); });
    return () => request.abort();
  }, [row.householdId]);
  return <SearchableSelect label="Người đăng ký" value={value ?? ''} onChange={onChange}
    loading={loading} error={loadError} fieldError={error} isDisabled={!row.householdId}
    options={row.householdId ? options.filter((item) => covers(item, row.registeredFrom, row.registeredUntil))
      .map((item) => ({ id: item.id, label: item.fullName })) : []} placeholder="Không chỉ định" />;
}

export default function BulkVehicleDialog({ households, onClose, onSaved }) {
  const fields = [
    { key: 'householdId', label: 'Hộ gia đình', common: true, width: '190px',
      render: (value, update, row, error) => <SearchableSelect label="Hộ gia đình" value={value ?? ''}
        onChange={update} options={householdOptions(households)} fieldError={error} /> },
    { key: 'licensePlate', label: 'Biển số' },
    { key: 'vehicleType', label: 'Loại xe', options: types, common: true },
    { key: 'registeredFrom', label: 'Hiệu lực từ', type: 'date', common: true },
    { key: 'registeredUntil', label: 'Đến trước ngày', type: 'date' },
    { key: 'registeredByMembershipId', label: 'Người đăng ký', width: '180px',
      render: (value, update, row, error) => <MemberField key={row.householdId} row={row} value={value} onChange={update} error={error} /> },
  ];
  return <BulkEntryDialog title="Đăng ký nhiều phương tiện" endpoint="/admin/bulk/vehicles" fields={fields}
    initial={{ vehicleType: 'MOTORBIKE', registeredFrom: businessToday() }} {...{ onClose, onSaved }} />;
}
