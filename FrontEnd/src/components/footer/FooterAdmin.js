import React from "react";
import { Flex, Text, useColorModeValue } from "@chakra-ui/react";

export default function Footer() {
  const textColor = useColorModeValue("gray.400", "white");
  return (
    <Flex justify="center" px={{ base: 4, md: 8 }} pb={6}>
      <Text color={textColor} textAlign="center">
        © {new Date().getFullYear()} BlueMoon. Bảo lưu mọi quyền.
      </Text>
    </Flex>
  );
}
