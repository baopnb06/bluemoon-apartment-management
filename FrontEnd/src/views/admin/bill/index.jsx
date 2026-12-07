import { Box, SimpleGrid, Tab, TabList, TabPanel, TabPanels, Tabs } from "@chakra-ui/react";
import BillTable from "./BillTable";
import AdminInvoices from "views/admin/invoices";
import { useEffect, useState, useCallback, useRef } from "react";
import axios from "axios";
import { columnsBillDataColumns } from "./ColumnsData";
import AdminFeePayments from "./AdminFeePayments";

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function Settings() {
  const [tableComplaintData, setTableComplaintData] = useState([]);
  const pollingIntervalRef = useRef(null); // lưu interval để clear sau này

  const fetchComplaintData = useCallback(async () => {
    try {
      const token = localStorage.getItem("token");
      if (!token) {
        console.error("Token not found");
        return;
      }

      const response = await axios.get(`${API_BASE_URL}/api/admin/bills`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      setTableComplaintData(response.data.data || response.data);
    } catch {
      console.error("Could not retrieve the bill list.");
    }
  }, []);

  useEffect(() => {
    // fetch ngay khi load
    fetchComplaintData();

    // Bắt đầu polling mỗi 10 giây
    pollingIntervalRef.current = setInterval(() => {
      fetchComplaintData();
    }, 1000000); // 2 giây

    // Clear interval khi component unmount
    return () => {
      clearInterval(pollingIntervalRef.current);
    };
  }, [fetchComplaintData]);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <Tabs colorScheme="brand" variant="enclosed">
        <TabList>
          <Tab>Khoản thu (Bill)</Tab>
          <Tab>Hóa đơn (Invoice)</Tab>
          <Tab>Thanh toán</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}>
            <SimpleGrid mb="20px" columns={{ sm: 1, md: 1 }} spacing={{ base: "20px", xl: "20px" }}>
              <BillTable
                columnsConfig={columnsBillDataColumns}
                tableData={tableComplaintData}
                refreshData={fetchComplaintData}
              />
            </SimpleGrid>
          </TabPanel>
          <TabPanel px={0}>
            <AdminInvoices embedded />
          </TabPanel>
          <TabPanel px={0}>
            <AdminFeePayments />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
