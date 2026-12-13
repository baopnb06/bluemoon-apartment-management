import { Flex, Icon, IconButton, Text } from '@/bluemoon/ui';
import { createColumnHelper } from '@tanstack/react-table';
import { MdEdit, MdVisibility } from '@/bluemoon/icons';

const columnHelper = createColumnHelper();

export default function columnsIcon({ handleEdit, handleView }) {
  return [
    columnHelper.display({
      id: 'actions',
      header: () => <Text fontSize="xs" color="gray.400">Options</Text>,
      cell: ({ row }) => {
        const account = row.original;
        return (
          <Flex>
            <IconButton
              aria-label="View account"
              icon={<Icon as={MdVisibility} />}
              size="sm"
              variant="ghost"
              onClick={() => handleView(account.id)}
            />
            <IconButton
              aria-label="Edit account"
              icon={<Icon as={MdEdit} color="blue.500" />}
              size="sm"
              variant="ghost"
              onClick={() => handleEdit(account.id)}
              isDisabled={!account.canEdit}
            />
          </Flex>
        );
      },
    }),
  ];
}
