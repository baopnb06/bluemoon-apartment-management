import { Box, SimpleGrid, Tab, TabList, TabPanel, TabPanels, Tabs, useDisclosure } from "@chakra-ui/react";
import Card from "components/card/Card";
import ApartmentRoomsPanel from "./ApartmentRoomsPanel";
import ApartmentTable from "./ApartmentTable";
import ApartmentFilterModal from "./FilterModal"; // Import modal filter
import { useEffect, useState, useCallback, useRef } from "react";
import axios from "axios";
import { columnsAppartmentDataColumns } from "./ColumnsData";

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function Settings() {
  const [tableComplaintData, setTableComplaintData] = useState(null);
  const [listError, setListError] = useState('');
  const pollingIntervalRef = useRef(null);
  const { isOpen: isFilterOpen, onOpen: onFilterOpen, onClose: onFilterClose } = useDisclosure();

  const fetchComplaintData = useCallback(async () => {
    try {
      const token = localStorage.getItem("token");
      if (!token) {
        setListError("Sign in to load apartments.");
        return;
      }

      const response = await axios.get(`${API_BASE_URL}/api/apartments/list`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      setTableComplaintData(response.data.data || response.data);
      setListError('');
    } catch {
      setListError("Could not retrieve the apartment list.");
    }
  }, []);

  const handleFilterSuccess = (newData) => {
    setTableComplaintData(newData);
    setListError('');
  };

  useEffect(() => {
    fetchComplaintData();

    pollingIntervalRef.current = setInterval(() => {
      fetchComplaintData();
    }, 1000000);

    return () => {
      clearInterval(pollingIntervalRef.current);
    };
  }, [fetchComplaintData]);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <Tabs variant="enclosed" colorScheme="brand" isLazy>
        <TabList>
          <Tab>Căn hộ &amp; phòng</Tab>
          <Tab>Danh sách / Import - Export</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <Card p={{ base: 4, md: 6 }}>
              <ApartmentRoomsPanel />
            </Card>
          </TabPanel>
          <TabPanel px={0}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <ApartmentTable
          columnsConfig={columnsAppartmentDataColumns}
          tableData={tableComplaintData}
          listError={listError}
          refreshData={fetchComplaintData}
        />
      </SimpleGrid>
      <ApartmentFilterModal
        isOpen={isFilterOpen}
        onClose={onFilterClose}
        onFilterSuccess={handleFilterSuccess}
      />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
