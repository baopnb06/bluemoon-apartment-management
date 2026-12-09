import { Button, Flex, Text } from '@chakra-ui/react';

export default function Pager({ listing, unit, onPage }) {
  if (!listing) return null;
  return (
    <Flex justify="space-between" align="center" wrap="wrap" gap={2} mt={4}>
      <Text fontSize="sm">{listing.totalElements} {unit}</Text>
      {listing.totalPages > 1 && (
        <Flex align="center" gap={3}>
          <Button size="sm" isDisabled={listing.page === 0} onClick={() => onPage(listing.page - 1)}>Trước</Button>
          <Text fontSize="sm">Trang {listing.page + 1} / {listing.totalPages}</Text>
          <Button size="sm" isDisabled={listing.page + 1 >= listing.totalPages}
            onClick={() => onPage(listing.page + 1)}>Sau</Button>
        </Flex>
      )}
    </Flex>
  );
}
