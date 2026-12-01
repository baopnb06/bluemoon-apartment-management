import { Box, SimpleGrid, Text } from "@chakra-ui/react";
import UserTable from "./UserTable";
import { useEffect, useState, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import axios from "axios";
import { columnsDataColumns } from "./ColumnsData";

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function Settings() {
  const [tableComplaintData, setTableComplaintData] = useState([]);
  const [error, setError] = useState("");
  const navigate = useNavigate();

  const fetchComplaintData = useCallback(async () => {
    try {
      const token = localStorage.getItem("token");
      if (!token) {
        navigate("/auth/sign-in", { replace: true });
        return;
      }

      const response = await axios.get(`${API_BASE_URL}/api/admin/users`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      setTableComplaintData(response.data.data || response.data);
      setError("");
    } catch (requestError) {
      setTableComplaintData([]);
      if (requestError.response?.status === 401) {
        localStorage.removeItem("token");
        navigate("/auth/sign-in", { replace: true });
      } else {
        setError(requestError.response?.status === 403
          ? "You do not have access to account administration."
          : "Could not load the account list.");
      }
    }
  }, [navigate]);

  useEffect(() => {
    fetchComplaintData();

    const pollingInterval = setInterval(() => {
      fetchComplaintData();
    }, 1000000);

    return () => {
      clearInterval(pollingInterval);
    };
  }, [fetchComplaintData]);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        {error ? <Text role="alert">{error}</Text> : (
          <UserTable
            columnsConfig={columnsDataColumns}
            tableData={tableComplaintData}
            refreshData={fetchComplaintData}
          />
        )}
      </SimpleGrid>
    </Box>
  );
}
