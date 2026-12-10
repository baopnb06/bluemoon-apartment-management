// Chakra imports
import { Box, Flex, Icon, Text } from "@chakra-ui/react";
import PropTypes from "prop-types";
import React from "react";
import Footer from "components/footer/FooterAuth";
import FixedPlugin from "components/fixedPlugin/FixedPlugin";
// Custom components
import { NavLink } from "react-router-dom";
// Assets
import { FaChevronLeft } from "react-icons/fa";

function AuthIllustration(props) {
  const { children, illustrationBackground } = props;
  // Chakra color mode
  return (
    <Flex position='relative' minH='100vh' w='100%' overflow='hidden'>
      <Flex
        position='relative'
        zIndex='1'
        minH='100vh'
        w={{ base: '100%', lg: '50%' }}
        mx={{ base: 'auto', lg: '0' }}
        px={{ base: 5, md: 10, xl: 16 }}
        py={{ base: 8, lg: 6 }}
        justifyContent='start'
        direction='column'>
        {children}
        <Box mt='auto' pt={6}>
          <Footer />
        </Box>
      </Flex>
      <Box
        display={{ base: 'none', lg: 'block' }}
        position='absolute'
        top='0'
        right='0'
        w='50%'
        h='100%'
        minH='100vh'>
        <Flex
          bg={`url(${illustrationBackground})`}
          justify='center'
          align='center'
          w='100%'
          h='100%'
          minH='100vh'
          bgSize='cover'
          bgPosition='center'
          borderBottomLeftRadius={{ lg: '120px', xl: '200px' }}
        />
      </Box>
      <FixedPlugin />
    </Flex>
  );
}
// PROPS

AuthIllustration.propTypes = {
  illustrationBackground: PropTypes.string,
  image: PropTypes.any,
};

export default AuthIllustration;
