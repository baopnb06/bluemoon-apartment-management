import { Box, SimpleGrid, Text } from "@/bluemoon/ui";
import UserTable from "@/bluemoon/views/admin/user/UserTable";
import { useEffect, useState, useCallback } from "react";
import { useNavigate } from "@/bluemoon/navigation";
import axios from "@/bluemoon/api";
import { columnsDataColumns } from "@/bluemoon/views/admin/user/ColumnsData";

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';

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
          ? "Bạn không có quyền quản lý tài khoản."
          : "Không tải được danh sách tài khoản.");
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
