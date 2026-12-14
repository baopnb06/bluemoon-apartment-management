import { AxiosHeaders } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { render } from 'vitest-browser-react'
import { page, userEvent } from 'vitest/browser'
import { BulkEntryDialog } from './BulkDialog'
import api from '@/bluemoon/api'

const label = 'Mã căn hộ'
const heading = 'Thêm nhiều căn hộ'
const endpoint = '/admin/bulk/apartments'

describe('BlueMoon bulk dialogs', () => {
  afterEach(() => vi.restoreAllMocks())

  it('requires an unchanged preview before submitting an atomic batch', async () => {
    const post = vi.spyOn(api, 'post').mockResolvedValue({
      data: { count: 1 }, status: 200, statusText: 'OK', headers: {}, config: { headers: new AxiosHeaders() },
    })
    const onSaved = vi.fn()
    await render(<BulkEntryDialog title={heading} endpoint={endpoint} fields={[{ key: 'apartmentNumber', label }]}
      onClose={() => {}} onSaved={onSaved} />)
    const dialog = page.getByRole('dialog', { name: heading })
    const field = dialog.getByRole('textbox', { name: label })
    const preview = dialog.getByRole('button', { name: 'Kiểm tra / Xem trước' })
    const save = dialog.getByRole('button', { name: 'Lưu tất cả' })

    await expect.element(save).toBeDisabled()
    await userEvent.fill(field, 'A101')
    await userEvent.click(preview)
    await expect.element(save).toBeEnabled()
    await userEvent.fill(field, 'A102')
    await expect.element(save).toBeDisabled()
    await userEvent.click(preview)
    await userEvent.click(save)
    await userEvent.click(dialog.getByRole('button', { name: 'Xác nhận' }))

    expect(post.mock.calls).toEqual([
      [endpoint, { rows: [{ apartmentNumber: 'A101' }] }, { params: { preview: true } }],
      [endpoint, { rows: [{ apartmentNumber: 'A102' }] }, { params: { preview: true } }],
      [endpoint, { rows: [{ apartmentNumber: 'A102' }] }, { params: { preview: false } }],
    ])
    expect(onSaved).toHaveBeenCalledWith({ count: 1 })
  })

  it('retains entered data and displays the corresponding backend row error', async () => {
    vi.spyOn(api, 'post').mockRejectedValue({
      response: { data: { detail: 'Kiểm tra lô.', errors: [{ row: 1, field: 'apartmentNumber', message: 'Mã căn hộ bị trùng.' }] } },
    })
    await render(<BulkEntryDialog title={heading} endpoint={endpoint} fields={[{ key: 'apartmentNumber', label }]}
      onClose={() => {}} onSaved={() => {}} />)
    const dialog = page.getByRole('dialog', { name: heading })
    const field = dialog.getByRole('textbox', { name: label })

    await userEvent.fill(field, 'A101')
    await userEvent.click(dialog.getByRole('button', { name: 'Kiểm tra / Xem trước' }))
    await expect.element(dialog.getByText('Mã căn hộ bị trùng.')).toBeVisible()
    await expect.element(field).toHaveValue('A101')
    await expect.element(dialog.getByRole('button', { name: 'Lưu tất cả' })).toBeDisabled()
  })
})
